package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.runtime.InputResult.Rejection;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.effect.PresentedChoice;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.world.ItemGroup;
import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

final class ResponseHandler {
    @FunctionalInterface
    interface Continuation {
        void resume(DialogueDefinition dialogue, Target target, List<Action> actions);
    }

    private final ConversationSession session;
    private final ActionContext context;
    private final MemoryWriter memory;
    private final TraceSink trace;
    private final LongSupplier clock;
    private final Continuation continuation;

    ResponseHandler(ConversationSession session, ActionContext context, MemoryWriter memory, TraceSink trace, LongSupplier clock,
            Continuation continuation) {
        this.session = session;
        this.context = context;
        this.memory = memory;
        this.trace = trace;
        this.clock = clock;
        this.continuation = continuation;
    }

    InputResult choose(Prompt prompt, String key) {
        Node.Choices choices = (Node.Choices) prompt.node();
        Choice choice = key == null ? null : choices.choices().stream().filter(c -> c.key().equals(key)).findFirst().orElse(null);
        if (choice == null) {
            return rejectChoice(key, Rejection.UNKNOWN_CHOICE, "No choice '" + key + "' at " + prompt.nodeRef());
        }
        Optional<PresentedChoice> shown = prompt.menu().find(key);
        if (shown.isEmpty()) {
            return rejectChoice(key, Rejection.CHOICE_UNAVAILABLE, "Choice was not offered");
        }
        if (shown.get().locked()) {
            return rejectChoice(key, Rejection.CHOICE_UNAVAILABLE, "Choice is locked");
        }
        String ref = prompt.dialogue().contentRef(choices.id(), key);
        if (choice.once() && memory.choiceTaken(ref)) {
            return rejectChoice(key, Rejection.CHOICE_UNAVAILABLE, "Choice was already taken");
        }
        Guard.Outcome outcome = Guard.test(choice.condition(), context);
        if (!outcome.passed()) {
            String error = outcome.error() == null ? "" : " (" + outcome.error() + ")";
            return rejectChoice(key, Rejection.CHOICE_UNAVAILABLE, "Condition " + Guard.describe(choice.condition()) + " no longer passes" + error);
        }
        memory.recordChoice(ref, clock.getAsLong());
        trace.record(new TraceEvent.ChoiceChosen(session.id(), ref));
        continuation.resume(prompt.dialogue(), choice.target(), choice.actions());
        return InputResult.ACCEPTED;
    }

    InputResult submitInput(Prompt prompt, String text) {
        Node.Input input = (Node.Input) prompt.node();
        String value = sanitize(text);
        if (value.codePointCount(0, value.length()) > input.maxLength()) {
            return rejectInput("submitInput", Rejection.TEXT_TOO_LONG, "Input exceeds " + input.maxLength() + " characters");
        }
        VariableRef ref;
        try {
            ref = VariableRef.parse(input.variable(), VariableScope.PLAYER);
        } catch (IllegalArgumentException e) {
            session.end(EndReason.ERROR, "Invalid input variable '" + input.variable() + "' at " + prompt.nodeRef());
            return InputResult.rejected(Rejection.SESSION_ENDED, "Invalid input variable");
        }
        Variables variables = context.variables();
        Value answer = Value.of(value);
        Target next = input.then();
        if (input.validation() == null || passes(input.validation(), variables.unobserved(), ref, answer)) {
            variables.set(ref, answer);
        } else {
            next = input.onInvalid() != null ? input.onInvalid() : new Target.Node(input.id());
        }
        continuation.resume(prompt.dialogue(), next, List.of());
        return InputResult.ACCEPTED;
    }

    private boolean passes(Condition validation, Variables variables, VariableRef ref, Value answer) {
        Optional<Value> previous = variables.find(ref);
        variables.set(ref, answer);
        try {
            return Guard.test(validation, context).passed();
        } finally {
            if (previous.isPresent()) {
                variables.set(ref, previous.get());
            } else {
                variables.remove(ref);
            }
        }
    }

    InputResult handIn(Prompt prompt, int offered) {
        Node.HandIn handIn = (Node.HandIn) prompt.node();
        if (offered <= 0) {
            continuation.resume(prompt.dialogue(), handIn.onCancel(), List.of());
            return InputResult.ACCEPTED;
        }
        int required = Math.min(NetLimits.MAX_HAND_IN_COUNT, handIn.totalCount());
        if (offered < required) {
            return rejectInput("handIn", Rejection.NOT_ENOUGH_ITEMS, "Offered " + offered + " of " + required);
        }
        List<ItemGroup> items = new ArrayList<>();
        for (ItemTake take : handIn.items()) {
            int available = context.world().countItems(take.matcher());
            if (available < take.count()) {
                return rejectInput("handIn", Rejection.NOT_ENOUGH_ITEMS, "Player holds " + available + " of " + take.count() + " " + take.matcher());
            }
            items.addAll(context.world().findItems(take.matcher(), take.count()));
        }
        if (handIn.consume() && !context.effects().takeAllItems(exactFirst(handIn.items()))) {
            return rejectInput("handIn", Rejection.NOT_ENOUGH_ITEMS, "The inventory cannot cover every item at once");
        }
        trace.record(new TraceEvent.ItemsHandedIn(session.id(), handIn.id(), items));
        continuation.resume(prompt.dialogue(), handIn.onSuccess(), List.of());
        return InputResult.ACCEPTED;
    }

    private static List<ItemTake> exactFirst(List<ItemTake> takes) {
        List<ItemTake> ordered = new ArrayList<>(takes.size());
        for (ItemTake take : takes) {
            if (!take.matcher().tag()) {
                ordered.add(take);
            }
        }
        for (ItemTake take : takes) {
            if (take.matcher().tag()) {
                ordered.add(take);
            }
        }
        return ordered;
    }

    private InputResult rejectChoice(String key, Rejection rejection, String detail) {
        trace.record(new TraceEvent.ChoiceRejected(session.id(), String.valueOf(key), detail));
        return InputResult.rejected(rejection, detail);
    }

    private InputResult rejectInput(String input, Rejection rejection, String detail) {
        trace.record(new TraceEvent.InputRejected(session.id(), input, rejection.name(), detail));
        return InputResult.rejected(rejection, detail);
    }

    static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().filter(cp -> !Character.isISOControl(cp)).forEach(out::appendCodePoint);
        return out.toString().strip();
    }
}
