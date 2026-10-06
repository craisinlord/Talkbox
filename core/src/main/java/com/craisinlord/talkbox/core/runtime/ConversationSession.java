package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.runtime.InputResult.Rejection;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.effect.PresentedChoice;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumeRules;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import com.craisinlord.talkbox.core.api.Value;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.LongFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public final class ConversationSession {
    private final UUID id;
    private final UUID playerId;
    private Participants participants;
    private final TriggerKind trigger;
    private final long seed;
    private final SessionListener listener;
    private final TraceSink trace;
    private final SessionVariables variables;
    private final Interpreter interpreter;
    private TbId dialogue;
    private SessionState state = SessionState.RUNNING;
    private long seq;
    private long awaitingSeq = -1;
    private EndReason endReason;
    private String endDetail = "";

    ConversationSession(UUID id, UUID playerId, Participants participants, TriggerKind trigger, long seed, SessionEnvironment env,
            SessionListener listener, TraceSink trace) {
        this.id = Objects.requireNonNull(id, "id");
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.participants = participants == null ? Participants.empty() : participants;
        this.trigger = trigger == null ? TriggerKind.API : trigger;
        this.seed = seed;
        this.listener = listener == null ? SessionListener.NONE : listener;
        this.trace = trace == null ? TraceSink.NONE : trace;
        ActionContext base = env.context(new ContextRequest(id, playerId, this.participants.primaryNpcId().orElse(null), this.participants));
        MemoryWriter memory = env.memory(playerId);
        this.variables = new SessionVariables(base.variables());
        this.interpreter = new Interpreter(this, env, base, variables, memory, new SplittableRandom(seed), this.trace);
    }

    public UUID id() {
        return id;
    }

    public UUID playerId() {
        return playerId;
    }

    public Participants participants() {
        return participants;
    }

    public TriggerKind trigger() {
        return trigger;
    }

    public long seed() {
        return seed;
    }

    public TbId dialogue() {
        return dialogue;
    }

    public SessionState state() {
        return state;
    }

    public boolean isActive() {
        return state != SessionState.ENDED;
    }

    public boolean waitsOnWorld() {
        return state == SessionState.IN_SEQUENCE || state == SessionState.WAITING && interpreter.awaitedEvent().isPresent();
    }

    public long seq() {
        return seq;
    }

    public long awaitingSeq() {
        return awaitingSeq;
    }

    public SessionCursor cursor() {
        return interpreter.cursor();
    }

    public int callDepth() {
        return interpreter.callDepth();
    }

    public List<PresentedChoice> presentedChoices() {
        return interpreter.presentedChoices();
    }

    public Optional<TbId> awaitedEvent() {
        return interpreter.awaitedEvent();
    }

    public Map<String, Value> sessionVariables() {
        return variables.snapshot();
    }

    public ActionContext context() {
        return interpreter.context();
    }

    public Optional<EndReason> endReason() {
        return Optional.ofNullable(endReason);
    }

    public String endDetail() {
        return endDetail;
    }

    public InputResult advance(long seq) {
        if (seq == awaitingSeq && interpreter.queueAdvance()) {
            return InputResult.ACCEPTED;
        }
        return handle("advance", seq, SessionState.AWAITING_ADVANCE, () -> {
            interpreter.advance();
            return InputResult.ACCEPTED;
        });
    }

    public boolean cuesReached(long seq, int reached) {
        if (state == SessionState.ENDED || seq != awaitingSeq) {
            return false;
        }
        try {
            return interpreter.cuesReached(seq, reached);
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Text cue failed: " + Guard.describeError(e));
            return false;
        }
    }

    public InputResult choose(long seq, String choiceKey) {
        return handle("choose", seq, SessionState.AWAITING_CHOICE, () -> interpreter.choose(choiceKey));
    }

    public InputResult submitInput(long seq, String text) {
        return handle("submitInput", seq, SessionState.AWAITING_INPUT, () -> interpreter.submitInput(text));
    }

    public InputResult handIn(long seq, int offeredCount) {
        return handle("handIn", seq, SessionState.AWAITING_HAND_IN, () -> interpreter.handIn(offeredCount));
    }

    public InputResult skipSequence(long seq) {
        return handle("skipSequence", seq, SessionState.IN_SEQUENCE, () -> {
            interpreter.finishExternal("sequence skipped");
            return InputResult.ACCEPTED;
        });
    }

    public InputResult finishSequence(long seq) {
        return handle("finishSequence", seq, SessionState.IN_SEQUENCE, () -> {
            interpreter.finishExternal("sequence finished");
            return InputResult.ACCEPTED;
        });
    }

    public InputResult finishTrade(long seq) {
        return handle("finishTrade", seq, SessionState.IN_TRADE, () -> {
            interpreter.finishExternal("trade closed");
            return InputResult.ACCEPTED;
        });
    }

    public ReloadOutcome reload(Predicate<TbId> changedDialogues, UnaryOperator<Participant> current) {
        if (state == SessionState.ENDED) {
            return ReloadOutcome.ENDED;
        }
        Participants before = participants;
        participants = Participants.of(before.all().stream().map(current).toList());
        ReloadOutcome outcome = participants.equals(before) ? ReloadOutcome.KEPT : ReloadOutcome.REFRESHED;
        if (!interpreter.dependsOn(changedDialogues)) {
            return outcome;
        }
        String position = cursor().toString();
        try {
            Optional<String> problem = interpreter.reload(changedDialogues);
            if (problem.isPresent()) {
                end(EndReason.STOPPED, "Talkbox content reloaded and " + problem.get());
            }
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Content reload failed: " + Guard.describeError(e));
        }
        outcome = isActive() ? ReloadOutcome.REFRESHED : ReloadOutcome.ENDED;
        trace.record(new TraceEvent.ContentReloaded(id, position, outcome.name().toLowerCase(Locale.ROOT)));
        return outcome;
    }

    public boolean reopenPrompt() {
        if (state != SessionState.AWAITING_CHOICE && state != SessionState.AWAITING_INPUT && state != SessionState.AWAITING_HAND_IN) {
            return false;
        }
        try {
            return interpreter.reopen();
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Re-opening the prompt failed: " + Guard.describeError(e));
            return false;
        }
    }

    public void close() {
        end(EndReason.CLOSED_BY_PLAYER, "Closed by player");
    }

    public void stop(EndReason reason, String detail) {
        end(Objects.requireNonNull(reason, "reason"), detail);
    }

    public void tick() {
        if (state == SessionState.ENDED) {
            return;
        }
        try {
            interpreter.tick();
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Tick failed: " + Guard.describeError(e));
        }
    }

    public boolean notifyEvent(TbId event) {
        if (state != SessionState.WAITING || event == null) {
            return false;
        }
        try {
            return interpreter.notifyEvent(event);
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Event handling failed: " + Guard.describeError(e));
            return false;
        }
    }

    public boolean answerNode(String link) {
        if (state != SessionState.WAITING) {
            return false;
        }
        try {
            return interpreter.answerNode(link);
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Node answer failed: " + Guard.describeError(e));
            return false;
        }
    }

    void announce(DialogueDefinition definition) {
        dialogue = definition.id();
        trace.record(new TraceEvent.SessionStarted(id, playerId, definition.id(), trigger.name().toLowerCase(Locale.ROOT), seed));
    }

    Optional<ResumePoint> findResume(DialogueDefinition definition) {
        return interpreter.findResume(definition);
    }

    Target prepare(DialogueDefinition definition, String startNode) {
        return interpreter.prepare(definition, startNode);
    }

    void saveResume(EndReason reason) {
        if (state != SessionState.ENDED) {
            interpreter.captureResume(reason);
        }
    }

    void beginResume(ResumePoint point) {
        try {
            interpreter.beginResume(point);
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Resume failed: " + Guard.describeError(e));
        }
    }

    void abort(String detail) {
        state = SessionState.ENDED;
        endReason = EndReason.ERROR;
        endDetail = detail == null ? "" : detail;
        interpreter.halt();
        trace.record(new TraceEvent.SessionEnded(id, endReason.name(), endDetail));
    }

    void begin(Target target) {
        try {
            interpreter.begin(target);
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Start failed: " + Guard.describeError(e));
        }
    }

    void transition(SessionState next) {
        if (state != SessionState.ENDED) {
            state = next;
        }
    }

    void prompt(SessionState next, LongFunction<ConversationEffect> effect) {
        if (state == SessionState.ENDED) {
            return;
        }
        long current = ++seq;
        awaitingSeq = current;
        state = next;
        listener.onEffect(this, effect.apply(current));
    }

    void emit(LongFunction<ConversationEffect> effect) {
        listener.onEffect(this, effect.apply(++seq));
    }

    void end(EndReason reason, String detail) {
        if (state == SessionState.ENDED) {
            return;
        }
        if (ResumeRules.interrupts(reason)) {
            interpreter.captureResume(reason);
        } else {
            interpreter.finishResume("conversation ended: " + reason.name().toLowerCase(Locale.ROOT));
        }
        state = SessionState.ENDED;
        endReason = reason;
        endDetail = detail == null ? "" : detail;
        interpreter.halt();
        trace.record(new TraceEvent.SessionEnded(id, reason.name(), endDetail));
        emit(current -> new ConversationEffect.End(current, reason, endDetail));
    }

    private InputResult handle(String input, long clientSeq, SessionState expected, Supplier<InputResult> action) {
        InputResult check = check(clientSeq, expected);
        if (!check.accepted()) {
            trace.record(new TraceEvent.InputRejected(id, input, check.rejection().name(), check.detail()));
            return check;
        }
        try {
            return action.get();
        } catch (RuntimeException e) {
            end(EndReason.ERROR, "Input " + input + " failed: " + Guard.describeError(e));
            return InputResult.rejected(Rejection.SESSION_ENDED, "Session ended after an internal error");
        }
    }

    private InputResult check(long clientSeq, SessionState expected) {
        if (state == SessionState.ENDED) {
            return InputResult.rejected(Rejection.SESSION_ENDED, "Session has ended");
        }
        if (clientSeq < awaitingSeq) {
            return InputResult.rejected(Rejection.STALE_SEQ, "seq " + clientSeq + " is older than " + awaitingSeq);
        }
        if (clientSeq > awaitingSeq) {
            return InputResult.rejected(Rejection.FUTURE_SEQ, "seq " + clientSeq + " was never issued (current " + awaitingSeq + ")");
        }
        if (state != expected) {
            return InputResult.rejected(Rejection.WRONG_STATE, "Session is " + state + ", not " + expected);
        }
        return InputResult.ACCEPTED;
    }

    @Override
    public String toString() {
        return "ConversationSession[" + id + " player=" + playerId + " " + state + " at " + cursor() + "]";
    }
}
