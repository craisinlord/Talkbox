package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.ArrayList;
import java.util.List;

public final class NodeSlots {
    private NodeSlots() {}

    public static List<TextSlot> of(DialogueDefinition dialogue, Node node) {
        TbId id = dialogue.id();
        List<TextSlot> slots = new ArrayList<>();
        if (node instanceof Node.Lines lines) {
            lines.lines().forEach(line -> slots.add(TextSlot.line(id, node.id(), line.key())));
        } else if (node instanceof Node.Choices choices) {
            if (present(choices.prompt())) {
                slots.add(TextSlot.prompt(id, node.id()));
            }
            for (Choice choice : choices.choices()) {
                slots.add(TextSlot.choice(id, node.id(), choice.key()));
                if (present(choice.lockedHint())) {
                    slots.add(TextSlot.hint(id, node.id(), choice.key()));
                }
            }
        } else if (node instanceof Node.HandIn handIn && present(handIn.prompt()) || node instanceof Node.Input input && present(input.prompt())) {
            slots.add(TextSlot.prompt(id, node.id()));
        }
        return slots;
    }

    private static boolean present(TextSource text) {
        return text != null && !text.isEmpty();
    }
}
