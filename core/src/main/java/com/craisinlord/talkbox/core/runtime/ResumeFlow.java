package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumePosition;
import com.craisinlord.talkbox.core.runtime.resume.ResumeRules;
import com.craisinlord.talkbox.core.runtime.resume.ResumeStore;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class ResumeFlow {
    static final String CONTINUE = "continue";
    static final String RESTART = "restart";

    private final ConversationSession session;
    private final SessionEnvironment env;
    private final ResumeStore store;
    private final TraceSink trace;
    private final Deque<Step> steps;
    private final Deque<Frame> frames;
    private final ResumeTracker tracker;
    private Node.Choices offer;
    private ResumePoint pending;
    private boolean touched;

    ResumeFlow(ConversationSession session, SessionEnvironment env, TraceSink trace, Deque<Step> steps, Deque<Frame> frames) {
        this.session = session;
        this.env = env;
        ResumeStore found = env.resumes(session.playerId());
        this.store = found == null ? ResumeStore.NONE : found;
        this.trace = trace;
        this.steps = steps;
        this.frames = frames;
        this.tracker = new ResumeTracker(frames);
    }

    ResumeTracker tracker() {
        return tracker;
    }

    void entered(DialogueDefinition dialogue, String node) {
        touched |= dialogue.resumable();
        tracker.entered(dialogue, node);
    }

    boolean dependsOn(Predicate<TbId> dialogues) {
        return pending != null && (dialogues.test(pending.owner()) || dialogues.test(pending.position().dialogue()));
    }

    boolean isOffer(Node node) {
        return offer != null && node == offer;
    }

    Optional<ResumePoint> find(DialogueDefinition start) {
        Optional<ResumePoint> point = store.find(key(start));
        if (point.isEmpty() || !point.get().start().equals(start.id()) && !point.get().owner().equals(start.id())) {
            return Optional.empty();
        }
        Optional<String> problem = ResumeRules.problem(point.get(), env.content(), env.gameTime());
        problem.ifPresent(reason -> drop(point.get().key(), reason));
        return problem.isPresent() ? Optional.empty() : point;
    }

    void begin(ResumePoint point, SessionVariables variables) {
        pending = point;
        touched = true;
        DialogueDefinition owner = env.content().dialogue(point.owner()).orElseThrow();
        if (owner.resume().mode() == ResumeSettings.Mode.OFFER) {
            offer = offer(owner.resume());
            steps.push(new Step.Present(owner, offer));
            trace.record(new TraceEvent.ResumeOffered(session.id(), point.key(), point.position().describe()));
        } else {
            resume(variables);
        }
    }

    void resume(SessionVariables variables) {
        offer = null;
        DialogueDefinition owner = env.content().dialogue(pending.owner()).orElseThrow();
        for (ResumePoint.Call call : pending.calls()) {
            frames.push(new Frame(call.dialogue(), call.then()));
        }
        for (Map.Entry<String, Value> variable : pending.variables().entrySet()) {
            variables.restore(variable.getKey(), variable.getValue());
        }
        trace.record(new TraceEvent.ResumeRestored(session.id(), pending.key(), pending.position().describe()));
        String bridgeNode = owner.resume().bridgeNode();
        if (bridgeNode != null && owner.node(bridgeNode).isPresent()) {
            frames.push(new Frame(owner.id(), null, null, pending));
            steps.push(new Step.Enter(owner.id(), bridgeNode));
        } else {
            steps.push(new Step.Restore(pending));
        }
        if (owner.resume().bridge() != null) {
            steps.push(new Step.Show(owner, ResumeSettings.BRIDGE_NODE, owner.resume().bridge(), false));
        }
    }

    void restart() {
        drop(pending.key(), "started over");
        pending = null;
        offer = null;
    }

    boolean restore(ResumePoint point) {
        pending = null;
        ResumePosition position = point.position();
        Optional<DialogueDefinition> dialogue = env.content().dialogue(position.dialogue());
        Optional<Node> node = dialogue.flatMap(found -> found.node(position.node()));
        if (node.isEmpty() || position.phase() == ResumePosition.Phase.ENTER) {
            steps.push(new Step.Enter(position.dialogue(), position.node()));
            return false;
        }
        if (position.phase() == ResumePosition.Phase.DONE) {
            return true;
        }
        Optional<List<Step>> exact = ResumeSteps.exact(dialogue.get(), node.get(), position);
        if (exact.isEmpty()) {
            if (node.get() instanceof Node.Lines && position.line() != null) {
                trace.record(new TraceEvent.ResumeRestored(session.id(), point.key(), position.dialogue() + "#" + position.node() + " from its start, line '"
                        + position.line() + "' no longer exists"));
            }
            steps.push(new Step.Enter(position.dialogue(), position.node()));
            return false;
        }
        exact.get().forEach(steps::push);
        tracker.restored(position);
        return true;
    }

    void capture(EndReason reason, DialogueDefinition start, DialogueDefinition current, String node, Supplier<Map<String, Value>> variables) {
        if (pending != null) {
            return;
        }
        Optional<DialogueDefinition> owner = owner(current);
        Optional<ResumePoint> point = owner.flatMap(found -> tracker.spot(found.resume().from(), current, node, session.state())
                .map(spot -> new ResumePoint(session.participants().primaryNpcId().orElse(null), start.id(), found.id(), spot.position(), spot.calls(),
                        variables.get(), env.gameTime(), reason.name().toLowerCase(Locale.ROOT))));
        if (point.isPresent()) {
            store.save(point.get());
            trace.record(new TraceEvent.ResumeSaved(session.id(), point.get().key(), point.get().position().describe(), point.get().reason()));
        } else if (touched) {
            store.clear(key(start));
        }
    }

    void finished(DialogueDefinition start, String why) {
        if (touched && store.clear(key(start))) {
            trace.record(new TraceEvent.ResumeDropped(session.id(), key(start), why));
        }
    }

    private Optional<DialogueDefinition> owner(DialogueDefinition current) {
        if (current != null && current.resumable()) {
            return Optional.of(current);
        }
        for (Frame frame : frames) {
            Optional<DialogueDefinition> caller = env.content().dialogue(frame.dialogue()).filter(DialogueDefinition::resumable);
            if (caller.isPresent()) {
                return caller;
            }
        }
        return Optional.empty();
    }

    private void drop(String key, String reason) {
        store.clear(key);
        trace.record(new TraceEvent.ResumeDropped(session.id(), key, reason));
    }

    private String key(DialogueDefinition start) {
        return ResumePoint.key(session.participants().primaryNpcId().orElse(null), start.id());
    }

    private static Node.Choices offer(ResumeSettings settings) {
        return new Node.Choices(ResumeSettings.BRIDGE_NODE, settings.prompt(), null, List.of(
                new Choice(CONTINUE, settings.continueText(), null, false, null, Target.END, List.of(), false, false),
                new Choice(RESTART, settings.restartText(), null, false, null, Target.END, List.of(), false, false)), 0, null, List.of());
    }
}
