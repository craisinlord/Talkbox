package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.debug.TraceEvent.ChoiceTrace;
import com.craisinlord.talkbox.core.debug.TraceEvent.ChoiceVisibility;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.runtime.effect.PresentedChoice;
import com.craisinlord.talkbox.core.state.MemoryView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record ChoiceMenu(List<PresentedChoice> presented, List<ChoiceTrace> traces) {
    static final ChoiceMenu EMPTY = new ChoiceMenu(List.of(), List.of());

    ChoiceMenu {
        presented = List.copyOf(presented);
        traces = List.copyOf(traces);
    }

    static ChoiceMenu build(DialogueDefinition dialogue, Node.Choices node, EvalContext ctx, MemoryView memory) {
        List<PresentedChoice> presented = new ArrayList<>();
        List<ChoiceTrace> traces = new ArrayList<>();
        for (Choice choice : node.choices()) {
            boolean taken = memory.choiceTaken(dialogue.contentRef(node.id(), choice.key()));
            String condition = Guard.describe(choice.condition());
            if (choice.once() && taken) {
                traces.add(new ChoiceTrace(choice.key(), ChoiceVisibility.HIDDEN_ONCE, true, condition, null));
                continue;
            }
            Guard.Outcome outcome = Guard.test(choice.condition(), ctx);
            if (!outcome.passed() && !choice.showLocked()) {
                traces.add(new ChoiceTrace(choice.key(), ChoiceVisibility.HIDDEN, taken, condition, outcome.error()));
                continue;
            }
            boolean locked = !outcome.passed();
            TextSource hint = locked ? lockedHint(choice, condition) : TextSource.EMPTY;
            presented.add(new PresentedChoice(choice.key(), choice.text(), locked, hint, choice.dimWhenTaken() && taken));
            traces.add(new ChoiceTrace(choice.key(), locked ? ChoiceVisibility.LOCKED : ChoiceVisibility.AVAILABLE, taken, condition, outcome.error()));
        }
        return new ChoiceMenu(presented, traces);
    }

    private static TextSource lockedHint(Choice choice, String condition) {
        if (choice.lockedHint() != null && !choice.lockedHint().isEmpty()) {
            return choice.lockedHint();
        }
        return TextSource.literal(condition);
    }

    Optional<PresentedChoice> find(String key) {
        return presented.stream().filter(c -> c.key().equals(key)).findFirst();
    }

    boolean hasSelectable() {
        return presented.stream().anyMatch(PresentedChoice::selectable);
    }
}
