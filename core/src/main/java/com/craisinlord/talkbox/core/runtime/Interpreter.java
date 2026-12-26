package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.addon.AddonNode;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.node.NodeResult;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.ContentLookup;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.content.TextCue;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.RunningActions;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.effect.PresentedChoice;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumePosition;
import com.craisinlord.talkbox.core.runtime.resume.ResumeRules;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

final class Interpreter {
    private static final int RECENT_NODES = 8;

    private enum WaitKind { NONE, TICKS, EVENT, EVENT_WITH_TIMEOUT }

    private final ConversationSession session;
    private final SessionEnvironment env;
    private final MemoryWriter memory;
    private final SessionContext context;
    private final LinePicker linePicker;
    private final ResponseHandler responses;
    private final TraceSink trace;
    private final RuntimeLimits limits;
    private final SessionVariables variables;
    private final ResumeFlow resume;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Deque<Frame> frames = new ArrayDeque<>();
    private final Deque<String> recentNodes = new ArrayDeque<>();
    private DialogueDefinition start;
    private DialogueDefinition definition;
    private String node;
    private String line;
    private boolean lineSeen;
    private int nodesSinceInteraction;
    private int entriesSinceNode;
    private boolean pumping;
    private Prompt pending;
    private int choiceTimeout;
    private WaitKind waitKind = WaitKind.NONE;
    private int waitRemaining;
    private TbId awaitedEvent;
    private Node.Addon awaitingAddon;
    private TbId awaitingDialogue;
    private LineCues cues = LineCues.NONE;
    private boolean advanceQueued;

    Interpreter(ConversationSession session, SessionEnvironment env, ActionContext base, SessionVariables variables, MemoryWriter memory,
            RandomGenerator random, TraceSink trace) {
        this.session = session;
        this.env = env;
        this.memory = memory;
        this.trace = trace;
        this.limits = env.limits();
        this.variables = variables;
        this.resume = new ResumeFlow(session, env, trace, steps, frames);
        this.context = new SessionContext(base, variables, memory, random, () -> definition == null ? null : definition.id(), env::gameTime);
        this.linePicker = new LinePicker(memory, random);
        this.responses = new ResponseHandler(session, context, memory, trace, env::gameTime, this::continueWith);
    }

    ActionContext context() {
        return context;
    }

    SessionCursor cursor() {
        return definition == null ? SessionCursor.NONE : new SessionCursor(definition.id(), node, line);
    }

    int callDepth() {
        return frames.size();
    }

    List<PresentedChoice> presentedChoices() {
        return pending == null ? List.of() : pending.menu().presented();
    }

    Optional<TbId> awaitedEvent() {
        return Optional.ofNullable(awaitedEvent);
    }

    Optional<ResumePoint> findResume(DialogueDefinition dialogue) {
        start = dialogue;
        return resume.find(dialogue);
    }

    Target prepare(DialogueDefinition dialogue, String startNode) {
        start = dialogue;
        if (startNode != null) {
            definition = dialogue;
            return new Target.Node(startNode);
        }
        return resolveEntry(dialogue);
    }

    void begin(Target target) {
        session.participants().primaryNpcId().ifPresent(npc -> memory.recordTalk(npc, now()));
        steps.push(new Step.Go(definition.id(), target));
        pump();
    }

    void beginResume(ResumePoint point) {
        definition = start;
        resume.begin(point, variables);
        pump();
    }

    void captureResume(EndReason reason) {
        if (definition != null) {
            resume.capture(reason, start, definition, node, variables::snapshot);
        }
    }

    void finishResume(String why) {
        resume.finished(start, why);
    }

    void halt() {
        advanceQueued = false;
        cues = LineCues.NONE;
        steps.clear();
        frames.clear();
        clearPending();
        waitKind = WaitKind.NONE;
        awaitedEvent = null;
        Node.Addon cancelled = awaitingAddon;
        awaitingAddon = null;
        if (cancelled != null) {
            AddonNode.cancelled(cancelled, context, session.id());
        }
    }

    boolean dependsOn(Predicate<TbId> dialogues) {
        if (definition == null) {
            return false;
        }
        return dialogues.test(definition.id()) || pending != null && dialogues.test(pending.dialogue().id()) || resume.dependsOn(dialogues)
                || frames.stream().anyMatch(frame -> dialogues.test(frame.dialogue()));
    }

    Optional<String> reload(Predicate<TbId> changed) {
        ContentLookup content = env.content();
        boolean resuming = ReloadSteps.hasBridge(steps)
                || node == null && (session.state() != SessionState.RUNNING || ReloadSteps.awaitsAdvance(steps));
        if (resuming && (resume.dependsOn(changed) || changed.test(definition.id()))) {
            return Optional.of("it was being resumed");
        }
        List<Frame> calls = new ArrayList<>();
        for (Frame frame : frames) {
            Frame current = changed.test(frame.dialogue()) ? reload(frame, content) : frame;
            if (current == null) {
                return Optional.of("the place in " + frame.dialogue() + " it was going back to no longer exists");
            }
            calls.add(current);
        }
        for (Step step : steps) {
            if (step instanceof Step.Restore restore && ResumeRules.broken(restore.point(), content).isPresent()) {
                return ResumeRules.broken(restore.point(), content);
            }
        }
        if (changed.test(definition.id())) {
            Optional<String> problem = reloadCurrent(content);
            if (problem.isPresent()) {
                return problem;
            }
        }
        start = content.dialogue(start.id()).orElse(start);
        frames.clear();
        frames.addAll(calls);
        return Optional.empty();
    }

    private static Frame reload(Frame frame, ContentLookup content) {
        DialogueDefinition dialogue = content.dialogue(frame.dialogue()).orElse(null);
        if (dialogue == null || frame.resume() != null && ResumeRules.broken(frame.resume(), content).isPresent()) {
            return null;
        }
        if (frame.node() != null && dialogue.node(frame.node()).orElse(null) instanceof Node.Call call) {
            return new Frame(frame.dialogue(), frame.node(), call.then(), frame.resume());
        }
        return exists(new Step.Go(frame.dialogue(), frame.then()), content) ? frame : null;
    }

    private static boolean exists(Step.Go go, ContentLookup content) {
        if (go.target() instanceof Target.Node next) {
            return content.dialogue(go.dialogue()).flatMap(found -> found.node(next.node())).isPresent();
        }
        if (go.target() instanceof Target.Dialogue jump) {
            return content.dialogue(jump.dialogue()).filter(found -> jump.node() == null || found.node(jump.node()).isPresent()).isPresent();
        }
        return true;
    }

    private Optional<String> reloadCurrent(ContentLookup content) {
        DialogueDefinition dialogue = content.dialogue(definition.id()).orElse(null);
        if (dialogue == null) {
            return Optional.of("dialogue " + definition.id() + " no longer exists");
        }
        Node before = node == null ? null : definition.node(node).orElse(null);
        if (before == null) {
            return keepSteps(dialogue, content);
        }
        Node now = dialogue.node(node).orElse(null);
        if (now == null || now.getClass() != before.getClass()) {
            return Optional.of("node '" + node + "' of " + definition.id() + (now == null ? " no longer exists" : " is another kind of node now"));
        }
        SessionState state = session.state();
        if (state == SessionState.AWAITING_CHOICE) {
            return reloadMenu(dialogue, (Node.Choices) before, (Node.Choices) now);
        }
        if (state == SessionState.AWAITING_HAND_IN || state == SessionState.AWAITING_INPUT) {
            reloadRequest(dialogue, before, now);
            return Optional.empty();
        }
        if (state == SessionState.IN_TRADE || state == SessionState.IN_SEQUENCE) {
            definition = dialogue;
            return Optional.empty();
        }
        ResumePosition at = resume.tracker().at(dialogue.id(), node);
        if (now instanceof Node.Lines lines) {
            return reloadLines(dialogue, (Node.Lines) before, lines, at);
        }
        if (now instanceof Node.ActionNode action) {
            return rebuilt(dialogue, ReloadSteps.action(dialogue, action, at));
        }
        if (now instanceof Node.Choices choices && at.choice() != null) {
            return reloadPicked(dialogue, (Node.Choices) before, choices, at);
        }
        if (now instanceof Node.Choices choices && steps.stream().anyMatch(step -> step instanceof Step.Present)) {
            return rebuilt(dialogue, ReloadSteps.menu(dialogue, choices, at));
        }
        return keepSteps(dialogue, content);
    }

    private Optional<String> keepSteps(DialogueDefinition dialogue, ContentLookup content) {
        for (Step step : steps) {
            if (step instanceof Step.Go go && !exists(go, content)) {
                return Optional.of("'" + go.target() + "' no longer exists");
            }
        }
        definition = dialogue;
        return Optional.empty();
    }

    private Optional<String> rebuilt(DialogueDefinition dialogue, List<Step> rebuilt) {
        definition = dialogue;
        steps.clear();
        rebuilt.forEach(steps::push);
        return Optional.empty();
    }

    private Optional<String> reloadLines(DialogueDefinition dialogue, Node.Lines before, Node.Lines now, ResumePosition at) {
        Optional<String> key = KeyMatch.find(ReloadSteps.keys(before.lines()), ReloadSteps.keys(now.lines()), line);
        if (line != null && key.isEmpty() && at.nodeActions() == 0) {
            return Optional.of("line '" + line + "' of " + nodeRef(dialogue, node) + " no longer exists");
        }
        boolean onScreen = line != null && (session.state() == SessionState.AWAITING_ADVANCE || ReloadSteps.awaitsAdvance(steps));
        DialogueDefinition previous = definition;
        String shown = line;
        line = key.orElse(null);
        resume.tracker().renamed(line, at.choice());
        rebuilt(dialogue, ReloadSteps.lines(dialogue, before, now, resume.tracker().at(dialogue.id(), node), List.copyOf(steps)));
        if (onScreen) {
            reloadShown(dialogue, previous, find(before, shown), find(now, line));
        }
        return Optional.empty();
    }

    private static Line find(Node.Lines lines, String key) {
        return lines.lines().stream().filter(candidate -> candidate.key().equals(key)).findFirst().orElseThrow();
    }

    private void reloadShown(DialogueDefinition dialogue, DialogueDefinition previous, Line before, Line now) {
        TbId speaker = speaker(now.speaker(), dialogue);
        boolean same = now.text().equals(before.text()) && speaker.equals(speaker(before.speaker(), previous))
                && Objects.equals(now.mood(), before.mood()) && Objects.equals(now.voiceClip(), before.voiceClip());
        if (!same) {
            String ref = dialogue.contentRef(node, now.key());
            advanceQueued = false;
            memory.recordSeen(ref, now());
            session.prompt(session.state(), seq -> new ConversationEffect.ShowLine(
                    seq, ref, speaker, now.text(), now.mood(), now.voiceClip(), lineSeen));
        }
        cues.replace(session.awaitingSeq(), speaker, now.cues());
    }

    private Optional<String> reloadMenu(DialogueDefinition dialogue, Node.Choices before, Node.Choices now) {
        ChoiceMenu menu = ChoiceMenu.build(dialogue, now, context, memory);
        if (!menu.hasSelectable()) {
            return Optional.of("nothing can be chosen at " + nodeRef(dialogue, now.id()));
        }
        boolean same = menu.presented().equals(pending.menu().presented()) && now.prompt().equals(before.prompt())
                && speaker(now.promptSpeaker(), dialogue).equals(speaker(before.promptSpeaker(), definition))
                && now.timeoutTicks() == before.timeoutTicks();
        definition = dialogue;
        if (same) {
            pending = new Prompt(dialogue, now, menu);
        } else {
            promptChoices(dialogue, now, menu, now.timeoutTicks() == before.timeoutTicks() ? choiceTimeout : Math.max(0, now.timeoutTicks()));
        }
        return Optional.empty();
    }

    private void reloadRequest(DialogueDefinition dialogue, Node before, Node now) {
        boolean sameSpeaker = speaker(null, dialogue).equals(speaker(null, definition));
        definition = dialogue;
        if (now instanceof Node.HandIn handIn && before instanceof Node.HandIn old) {
            if (sameSpeaker && handIn.prompt().equals(old.prompt()) && handIn.items().equals(old.items())) {
                pending = new Prompt(dialogue, handIn);
            } else {
                promptHandIn(dialogue, handIn);
            }
        } else if (now instanceof Node.Input input && before instanceof Node.Input old) {
            if (sameSpeaker && input.prompt().equals(old.prompt()) && input.maxLength() == old.maxLength()) {
                pending = new Prompt(dialogue, input);
            } else {
                promptInput(dialogue, input);
            }
        }
    }

    private Optional<String> reloadPicked(DialogueDefinition dialogue, Node.Choices before, Node.Choices now, ResumePosition at) {
        Optional<String> key = KeyMatch.find(before.choices().stream().map(Choice::key).toList(), now.choices().stream().map(Choice::key).toList(),
                at.choice());
        if (key.isEmpty()) {
            return Optional.of("choice '" + at.choice() + "' of " + nodeRef(dialogue, now.id()) + " no longer exists");
        }
        Choice picked = now.choices().stream().filter(choice -> choice.key().equals(key.get())).findFirst().orElseThrow();
        resume.tracker().renamed(null, key.get());
        return rebuilt(dialogue, ReloadSteps.picked(dialogue, picked, at));
    }

    boolean answerNode(String link) {
        Node.Addon addon = awaitingAddon;
        if (session.state() != SessionState.WAITING || addon == null || !addon.links().containsKey(link)) {
            return false;
        }
        interacted();
        resume(addon.type() + " answered " + link);
        steps.push(new Step.Go(awaitingDialogue, addon.links().get(link).orElse(null)));
        pump();
        return true;
    }

    boolean cuesReached(long seq, int reached) {
        if (!cues.matches(seq)) {
            return false;
        }
        runCues(reached, true);
        return true;
    }

    private void runCues(int limit, boolean visuals) {
        LineCues line = cues;
        while (line == cues && session.isActive() && line.hasNext(limit)) {
            TextCue cue = line.take();
            resume.tracker().cued(line.ran());
            if (cue instanceof TextCue.Run run) {
                runCue(run);
            } else if (visuals && cue instanceof TextCue.Gesture gesture) {
                session.emit(seq -> new ConversationEffect.Animate(seq, line.speaker(), ConversationEffect.Animate.Kind.GESTURE, gesture.name(), gesture.ticks()));
            } else if (visuals && cue instanceof TextCue.Emote emote) {
                session.emit(seq -> new ConversationEffect.Animate(seq, line.speaker(), ConversationEffect.Animate.Kind.EMOTE, emote.name(), emote.ticks()));
            }
        }
    }

    private void runCue(TextCue.Run run) {
        String name = "[action=" + run.name() + "]";
        boolean ended;
        try {
            ended = ActionRunner.runToEnd(run.actions(), context);
        } catch (RuntimeException e) {
            String error = Guard.describeError(e);
            trace.record(new TraceEvent.ActionFailed(session.id(), name, error));
            session.end(EndReason.ERROR, "Action " + name + " failed at " + position() + ": " + error);
            return;
        }
        trace.record(new TraceEvent.ActionRun(session.id(), name, ended ? "end" : "done"));
        if (ended) {
            session.end(EndReason.ENDED_BY_ACTION, name);
        }
    }

    void advance() {
        finishLine();
        pump();
    }

    boolean queueAdvance() {
        if (session.state() != SessionState.WAITING && session.state() != SessionState.RUNNING
                || steps.stream().noneMatch(step -> step instanceof Step.AwaitAdvance)) {
            return false;
        }
        advanceQueued = true;
        return true;
    }

    private void awaitAdvance() {
        if (advanceQueued) {
            finishLine();
        } else {
            session.transition(SessionState.AWAITING_ADVANCE);
        }
    }

    private void finishLine() {
        advanceQueued = false;
        interacted();
        runCues(cues.size(), false);
        if (!session.isActive()) {
            return;
        }
        cues = LineCues.NONE;
        session.transition(SessionState.RUNNING);
    }

    InputResult choose(String key) {
        if (resume.isOffer(pending.node())) {
            return chooseOffer(key);
        }
        resume.tracker().picking(key);
        return responses.choose(pending, key);
    }

    private InputResult chooseOffer(String key) {
        if (pending.menu().find(key).isEmpty()) {
            return InputResult.rejected(InputResult.Rejection.UNKNOWN_CHOICE, "No choice '" + key + "' at " + pending.nodeRef());
        }
        clearPending();
        interacted();
        session.transition(SessionState.RUNNING);
        if (key.equals(ResumeFlow.CONTINUE)) {
            resume.resume(variables);
        } else {
            resume.restart();
            Target target = resolveEntry(start);
            if (target == null) {
                session.end(EndReason.ERROR, "No entry of " + start.id() + " matched");
                return InputResult.ACCEPTED;
            }
            session.participants().primaryNpcId().ifPresent(npc -> memory.recordTalk(npc, now()));
            steps.push(new Step.Go(start.id(), target));
        }
        pump();
        return InputResult.ACCEPTED;
    }

    InputResult submitInput(String text) {
        return responses.submitInput(pending, text);
    }

    InputResult handIn(int offered) {
        return responses.handIn(pending, offered);
    }

    boolean reopen() {
        if (pending == null) {
            return false;
        }
        DialogueDefinition dialogue = pending.dialogue();
        Node node = pending.node();
        clearPending();
        if (node instanceof Node.Choices choices) {
            session.transition(SessionState.RUNNING);
            present(new Step.Present(dialogue, choices));
            if (session.state() == SessionState.RUNNING) {
                pump();
            }
            return true;
        }
        if (node instanceof Node.HandIn || node instanceof Node.Input) {
            dispatch(dialogue, node);
            return true;
        }
        return false;
    }

    void finishExternal(String cause) {
        trace.record(new TraceEvent.ActionResumed(session.id(), cause));
        interacted();
        session.transition(SessionState.RUNNING);
        boolean fromMenu = definition != null && node != null && definition.node(node).filter(n -> n instanceof Node.Choices).isPresent();
        if (fromMenu) {
            steps.push(new Step.Enter(definition.id(), node));
        } else {
            completePath();
        }
        pump();
    }

    void tick() {
        SessionState state = session.state();
        if (state == SessionState.WAITING) {
            nodesSinceInteraction = 0;
            if (waitKind == WaitKind.TICKS && --waitRemaining <= 0) {
                resume("wait finished");
            } else if (waitKind == WaitKind.EVENT_WITH_TIMEOUT && --waitRemaining <= 0) {
                resume("event " + awaitedEvent + " timed out");
            }
        } else if (state == SessionState.AWAITING_CHOICE && choiceTimeout > 0 && --choiceTimeout == 0) {
            timeoutChoice();
        }
        if (session.state() == SessionState.RUNNING) {
            pump();
        }
    }

    boolean notifyEvent(TbId event) {
        if (session.state() != SessionState.WAITING || awaitingAddon != null || awaitedEvent == null || !awaitedEvent.equals(event)) {
            return false;
        }
        resume("event " + event);
        pump();
        return true;
    }

    private void pump() {
        if (pumping) {
            return;
        }
        pumping = true;
        try {
            int budget = limits.stepsPerTick();
            while (session.state() == SessionState.RUNNING) {
                env.settle();
                if (session.state() != SessionState.RUNNING) {
                    return;
                }
                if (steps.isEmpty()) {
                    completePath();
                    continue;
                }
                if (budget-- <= 0) {
                    return;
                }
                Step step = steps.pop();
                try {
                    execute(step);
                } catch (RuntimeException e) {
                    session.end(EndReason.ERROR, "Internal error at " + position() + ": " + Guard.describeError(e));
                }
            }
        } finally {
            pumping = false;
        }
    }

    private void execute(Step step) {
        if (step instanceof Step.Go go) {
            go(go);
        } else if (step instanceof Step.Enter enter) {
            enter(enter);
        } else if (step instanceof Step.Show show) {
            show(show);
        } else if (step instanceof Step.Run run) {
            run(run);
        } else if (step instanceof Step.Restore restore) {
            restore(restore.point());
        } else if (step instanceof Step.Present present) {
            present(present);
        } else if (step instanceof Step.Select select) {
            select(select);
        } else if (step instanceof Step.AwaitAdvance) {
            awaitAdvance();
        }
    }

    private void go(Step.Go go) {
        steps.clear();
        Target target = go.target();
        if (target == null) {
            completePath();
        } else if (target instanceof Target.End) {
            session.end(EndReason.FINISHED, "Reached @end");
        } else if (target instanceof Target.Return) {
            returnFromCall();
        } else if (target instanceof Target.Node next) {
            steps.push(new Step.Enter(go.dialogue(), next.node()));
        } else if (target instanceof Target.Dialogue jump) {
            steps.push(jump.node() == null ? new Step.Select(jump.dialogue()) : new Step.Enter(jump.dialogue(), jump.node()));
        } else if (target instanceof Target.Trade trade) {
            session.prompt(SessionState.IN_TRADE, seq -> new ConversationEffect.OpenTrade(seq, trade.trade()));
        } else if (target instanceof Target.Sequence sequence) {
            session.prompt(SessionState.IN_SEQUENCE, seq -> new ConversationEffect.StartSequence(seq, sequence.sequence()));
        }
    }

    private void completePath() {
        if (frames.isEmpty()) {
            session.end(EndReason.FINISHED, "Dialogue completed");
        } else {
            returnFromCall();
        }
    }

    private void returnFromCall() {
        if (frames.isEmpty()) {
            session.end(EndReason.FINISHED, "Returned with an empty call stack");
            return;
        }
        Frame frame = frames.pop();
        if (frame.resume() != null) {
            steps.clear();
            steps.push(new Step.Restore(frame.resume()));
            return;
        }
        steps.push(new Step.Go(frame.dialogue(), frame.then()));
    }

    private void restore(ResumePoint point) {
        if (resume.restore(point)) {
            definition = env.content().dialogue(point.position().dialogue()).orElseThrow();
            node = point.position().node();
            line = point.position().line();
        }
    }

    private void enter(Step.Enter enter) {
        Optional<DialogueDefinition> dialogue = env.content().dialogue(enter.dialogue());
        if (dialogue.isEmpty()) {
            session.end(EndReason.ERROR, "Unknown dialogue " + enter.dialogue());
            return;
        }
        Optional<Node> target = dialogue.get().node(enter.node());
        if (target.isEmpty()) {
            session.end(EndReason.ERROR, "Unknown node '" + enter.node() + "' in " + enter.dialogue());
            return;
        }
        entriesSinceNode = 0;
        nodesSinceInteraction++;
        remember(nodeRef(dialogue.get(), enter.node()));
        if (nodesSinceInteraction > limits.maxNodesWithoutInteraction()) {
            session.end(EndReason.LOOP_GUARD, "Visited " + limits.maxNodesWithoutInteraction()
                    + " nodes without player interaction; last: " + String.join(" > ", recentNodes));
            return;
        }
        definition = dialogue.get();
        node = enter.node();
        line = null;
        resume.entered(definition, node);
        memory.recordNodeVisit(definition.id(), node, now());
        trace.record(new TraceEvent.NodeEntered(session.id(), definition.id(), node, frames.size()));
        dispatch(definition, target.get());
    }

    private void dispatch(DialogueDefinition dialogue, Node target) {
        if (target instanceof Node.Lines lines) {
            enterLines(dialogue, lines);
        } else if (target instanceof Node.Choices choices) {
            steps.push(new Step.Present(dialogue, choices));
            pushActions(choices.actions());
        } else if (target instanceof Node.BranchNode branch) {
            branch(dialogue, branch);
        } else if (target instanceof Node.ActionNode action) {
            steps.push(new Step.Go(dialogue.id(), action.then()));
            pushActions(action.actions());
        } else if (target instanceof Node.Call call) {
            call(dialogue, call);
        } else if (target instanceof Node.HandIn handIn) {
            promptHandIn(dialogue, handIn);
        } else if (target instanceof Node.Input input) {
            promptInput(dialogue, input);
        } else if (target instanceof Node.Gift gift) {
            GiftStep.Outcome given = GiftStep.give(gift, context, nodeRef(dialogue, gift.id()), session.id());
            trace.record(given.trace());
            steps.push(new Step.Go(dialogue.id(), given.next()));
        } else if (target instanceof Node.Jump jump) {
            steps.push(new Step.Go(dialogue.id(), jump.target()));
        } else if (target instanceof Node.Addon addon) {
            enterAddon(dialogue, addon);
        }
    }

    private void promptHandIn(DialogueDefinition dialogue, Node.HandIn handIn) {
        pending = new Prompt(dialogue, handIn);
        session.prompt(SessionState.AWAITING_HAND_IN, seq -> new ConversationEffect.RequestHandIn(
                seq, handIn.prompt(), speaker(null, dialogue), handIn.items()));
    }

    private void promptInput(DialogueDefinition dialogue, Node.Input input) {
        pending = new Prompt(dialogue, input);
        session.prompt(SessionState.AWAITING_INPUT, seq -> new ConversationEffect.RequestInput(
                seq, input.prompt(), speaker(null, dialogue), input.maxLength()));
    }

    private void enterAddon(DialogueDefinition dialogue, Node.Addon addon) {
        String name = addon.type() + " at " + nodeRef(dialogue, addon.id());
        NodeResult result = AddonNode.enter(addon, context, session.id());
        if (!session.isActive()) {
            return;
        }
        if (result == null) {
            session.end(EndReason.ERROR, "Node type " + name + " failed");
        } else if (result instanceof NodeResult.Go go) {
            followLink(dialogue, addon, go.link(), name);
        } else if (result instanceof NodeResult.Wait wait) {
            if (followLink(dialogue, addon, wait.link(), name)) {
                suspend(name, WaitKind.TICKS, wait.ticks(), null);
            }
        } else if (result instanceof NodeResult.AwaitAnswer answer) {
            boolean timed = answer.timeoutTicks() > 0;
            if (!timed || followLink(dialogue, addon, answer.timeoutLink(), name)) {
                awaitingAddon = addon;
                awaitingDialogue = dialogue.id();
                suspend(name, timed ? WaitKind.EVENT_WITH_TIMEOUT : WaitKind.EVENT, answer.timeoutTicks(), addon.type());
            }
        } else {
            session.end(EndReason.ENDED_BY_ACTION, name);
        }
    }

    private boolean followLink(DialogueDefinition dialogue, Node.Addon addon, String link, String name) {
        if (!addon.links().containsKey(link)) {
            session.end(EndReason.ERROR, "Node type " + name + " has no link '" + link + "', only " + addon.links().keySet());
            return false;
        }
        steps.push(new Step.Go(dialogue.id(), addon.links().get(link).orElse(null)));
        return true;
    }

    private void enterLines(DialogueDefinition dialogue, Node.Lines lines) {
        steps.push(new Step.Go(dialogue.id(), lines.then()));
        pushActions(lines.actions());
        if (lines.mode() == Node.LineMode.ALL) {
            for (int i = lines.lines().size() - 1; i >= 0; i--) {
                steps.push(new Step.Show(dialogue, lines.id(), lines.lines().get(i), false));
            }
        } else {
            linePicker.pick(dialogue, lines, l -> lineEligible(dialogue, lines.id(), l))
                    .ifPresent(picked -> steps.push(new Step.Show(dialogue, lines.id(), picked, true)));
        }
    }

    private boolean lineEligible(DialogueDefinition dialogue, String nodeId, Line candidate) {
        Guard.Outcome outcome = Guard.test(candidate.condition(), context);
        if (!outcome.passed()) {
            trace.record(new TraceEvent.LineSkipped(session.id(), dialogue.contentRef(nodeId, candidate.key()),
                    Guard.describe(candidate.condition()), outcome.error()));
        }
        return outcome.passed();
    }

    private void show(Step.Show show) {
        DialogueDefinition dialogue = show.dialogue();
        Line shown = show.line();
        if (!show.checked() && !lineEligible(dialogue, show.node(), shown)) {
            return;
        }
        String ref = dialogue.contentRef(show.node(), shown.key());
        boolean seen = memory.lastSeen(ref).isPresent();
        memory.recordSeen(ref, now());
        line = shown.key();
        lineSeen = seen;
        advanceQueued = false;
        resume.tracker().shown(line, show.firstAction(), show.ranCues());
        TbId speaker = speaker(shown.speaker(), dialogue);
        trace.record(new TraceEvent.LineShown(session.id(), ref, speaker, seen));
        session.prompt(SessionState.RUNNING, seq -> new ConversationEffect.ShowLine(
                seq, ref, speaker, shown.text(), shown.mood(), shown.voiceClip(), seen));
        cues = new LineCues(session.awaitingSeq(), speaker, shown.cues(), show.ranCues());
        steps.push(new Step.AwaitAdvance());
        if (show.firstAction() < shown.actions().size()) {
            steps.push(new Step.Run(shown.actions(), show.firstAction()));
        }
    }

    private void run(Step.Run run) {
        Action action = run.actions().get(run.index());
        if (run.index() + 1 < run.actions().size()) {
            steps.push(new Step.Run(run.actions(), run.index() + 1));
        }
        resume.tracker().ran(definition == null || node == null ? null : definition.node(node).orElse(null), run.actions(), run.index() + 1);
        String name = Guard.describe(action);
        ActionResult result;
        try {
            result = RunningActions.execute(action, context);
        } catch (RuntimeException e) {
            String error = Guard.describeError(e);
            trace.record(new TraceEvent.ActionFailed(session.id(), name, error));
            session.end(EndReason.ERROR, "Action " + name + " failed at " + position() + ": " + error);
            return;
        }
        if (result == null) {
            result = ActionResult.DONE;
        }
        trace.record(new TraceEvent.ActionRun(session.id(), name, Guard.describe(result)));
        if (result instanceof ActionResult.WaitTicks wait) {
            suspend(name, WaitKind.TICKS, wait.ticks(), null);
        } else if (result instanceof ActionResult.AwaitEvent await) {
            if (await.event() == null) {
                if (await.timeoutTicks() > 0) {
                    suspend(name, WaitKind.TICKS, await.timeoutTicks(), null);
                }
            } else {
                WaitKind kind = await.timeoutTicks() > 0 ? WaitKind.EVENT_WITH_TIMEOUT : WaitKind.EVENT;
                suspend(name, kind, Math.max(0, await.timeoutTicks()), await.event());
            }
        } else if (result instanceof ActionResult.EndConversation) {
            session.end(EndReason.ENDED_BY_ACTION, name);
        }
    }

    private void suspend(String action, WaitKind kind, int ticks, TbId event) {
        waitKind = kind;
        waitRemaining = ticks;
        awaitedEvent = event;
        session.transition(SessionState.WAITING);
        trace.record(new TraceEvent.ActionPaused(session.id(), action, ticks, event));
        session.emit(seq -> new ConversationEffect.Wait(seq, ticks, event));
    }

    private void resume(String cause) {
        waitKind = WaitKind.NONE;
        awaitedEvent = null;
        awaitingAddon = null;
        trace.record(new TraceEvent.ActionResumed(session.id(), cause));
        session.transition(SessionState.RUNNING);
    }

    private void present(Step.Present present) {
        DialogueDefinition dialogue = present.dialogue();
        Node.Choices choices = present.node();
        ChoiceMenu built = ChoiceMenu.build(dialogue, choices, context, memory);
        String ref = nodeRef(dialogue, choices.id());
        if (!resume.isOffer(choices)) {
            resume.tracker().menu(dialogue, choices.id());
        }
        trace.record(new TraceEvent.ChoicesPresented(session.id(), ref, built.traces()));
        if (!built.hasSelectable()) {
            if (choices.onTimeout() != null) {
                steps.push(new Step.Go(dialogue.id(), choices.onTimeout()));
            } else {
                session.end(EndReason.ERROR, "No selectable choices at " + ref);
            }
            return;
        }
        promptChoices(dialogue, choices, built, Math.max(0, choices.timeoutTicks()));
    }

    private void promptChoices(DialogueDefinition dialogue, Node.Choices choices, ChoiceMenu menu, int timeout) {
        pending = new Prompt(dialogue, choices, menu);
        choiceTimeout = timeout;
        TbId speaker = speaker(choices.promptSpeaker(), dialogue);
        session.prompt(SessionState.AWAITING_CHOICE, seq -> new ConversationEffect.ShowChoices(
                seq, nodeRef(dialogue, choices.id()), choices.prompt(), speaker, menu.presented(), timeout));
    }

    private void timeoutChoice() {
        DialogueDefinition dialogue = pending.dialogue();
        Node.Choices choices = (Node.Choices) pending.node();
        trace.record(new TraceEvent.ChoiceTimedOut(session.id(), pending.nodeRef(), Guard.describe(choices.onTimeout())));
        clearPending();
        nodesSinceInteraction = 0;
        session.transition(SessionState.RUNNING);
        steps.push(new Step.Go(dialogue.id(), choices.onTimeout()));
    }

    private void branch(DialogueDefinition dialogue, Node.BranchNode branch) {
        String ref = nodeRef(dialogue, branch.id());
        for (int i = 0; i < branch.branches().size(); i++) {
            Node.Branch candidate = branch.branches().get(i);
            if (Guard.test(candidate.condition(), context).passed()) {
                trace.record(new TraceEvent.BranchTaken(session.id(), ref, i, Guard.describe(candidate.condition()),
                        Guard.describe(candidate.target())));
                steps.push(new Step.Go(dialogue.id(), candidate.target()));
                return;
            }
        }
        trace.record(new TraceEvent.BranchTaken(session.id(), ref, -1, "otherwise", Guard.describe(branch.otherwise())));
        steps.push(new Step.Go(dialogue.id(), branch.otherwise()));
    }

    private void call(DialogueDefinition dialogue, Node.Call call) {
        if (frames.size() >= limits.maxCallDepth()) {
            session.end(EndReason.ERROR, "Call depth limit " + limits.maxCallDepth() + " exceeded at " + nodeRef(dialogue, call.id()));
            return;
        }
        frames.push(new Frame(dialogue.id(), call.id(), call.then(), null));
        steps.push(new Step.Go(dialogue.id(), new Target.Dialogue(call.dialogue(), call.node())));
    }

    private void select(Step.Select select) {
        Optional<DialogueDefinition> dialogue = env.content().dialogue(select.dialogue());
        if (dialogue.isEmpty()) {
            session.end(EndReason.ERROR, "Unknown dialogue " + select.dialogue());
            return;
        }
        remember(select.dialogue().toString());
        if (++entriesSinceNode > limits.maxNodesWithoutInteraction()) {
            session.end(EndReason.LOOP_GUARD, "Entries led through " + limits.maxNodesWithoutInteraction()
                    + " dialogues without reaching a node; last: " + String.join(" > ", recentNodes));
            return;
        }
        Target target = resolveEntry(dialogue.get());
        if (target == null) {
            session.end(EndReason.ERROR, "No entry of " + select.dialogue() + " matched");
            return;
        }
        steps.push(new Step.Go(dialogue.get().id(), target));
    }

    private Target resolveEntry(DialogueDefinition dialogue) {
        definition = dialogue;
        node = null;
        line = null;
        if (dialogue.entries().isEmpty()) {
            return dialogue.nodes().keySet().stream().findFirst().map(first -> (Target) new Target.Node(first)).orElse(null);
        }
        EntrySelection selection = EntrySelector.select(dialogue, context);
        trace.record(new TraceEvent.EntrySelected(session.id(), selection.trace()));
        Optional<Entry> chosen = selection.chosen();
        chosen.ifPresent(entry -> memory.recordSeen(EntrySelector.entryRef(dialogue, entry), now()));
        return chosen.map(Entry::target).orElse(null);
    }

    private void continueWith(DialogueDefinition dialogue, Target target, List<Action> actions) {
        if (pending != null && pending.node() instanceof Node.Choices) {
            resume.tracker().picked();
        }
        clearPending();
        interacted();
        session.transition(SessionState.RUNNING);
        steps.push(new Step.Go(dialogue.id(), target));
        pushActions(actions);
        pump();
    }

    private void clearPending() {
        pending = null;
        choiceTimeout = 0;
    }

    private void pushActions(List<Action> actions) {
        if (!actions.isEmpty()) {
            steps.push(new Step.Run(actions, 0));
        }
    }

    private TbId speaker(TbId explicit, DialogueDefinition dialogue) {
        if (explicit != null) {
            return explicit;
        }
        if (dialogue.defaultSpeaker() != null) {
            return dialogue.defaultSpeaker();
        }
        return session.participants().fallbackSpeaker();
    }

    private void interacted() {
        nodesSinceInteraction = 0;
        recentNodes.clear();
    }

    private void remember(String ref) {
        if (recentNodes.size() == RECENT_NODES) {
            recentNodes.pollFirst();
        }
        recentNodes.addLast(ref);
    }

    private String position() {
        return definition == null ? "(start)" : nodeRef(definition, node == null ? "?" : node);
    }

    private long now() {
        return env.gameTime();
    }

    private static String nodeRef(DialogueDefinition dialogue, String nodeId) {
        return dialogue.id() + "#" + nodeId;
    }
}
