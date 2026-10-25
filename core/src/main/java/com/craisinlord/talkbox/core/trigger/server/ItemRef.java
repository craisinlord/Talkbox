package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import java.util.Optional;

public record ItemRef(String dialogue, String node, String speaker, String npc, String sequence, int consume) {
    public static final String TAG = "talkbox";
    public static final int MAX_CONSUME = 64;

    public ItemRef {
        dialogue = blankToNull(dialogue);
        node = blankToNull(node);
        speaker = blankToNull(speaker);
        npc = blankToNull(npc);
        sequence = blankToNull(sequence);
        consume = Math.max(0, Math.min(MAX_CONSUME, consume));
    }

    public boolean hasStart() {
        return dialogue != null || sequence != null;
    }

    public Optional<Target> target() {
        try {
            if (sequence != null) {
                return Optional.of(new Target.Sequence(TbId.parse(sequence, TbId.DEFAULT_NAMESPACE)));
            }
            if (dialogue == null) {
                return Optional.empty();
            }
            int hash = dialogue.indexOf('#');
            String id = hash >= 0 ? dialogue.substring(0, hash) : dialogue;
            String inlineNode = hash >= 0 ? blankToNull(dialogue.substring(hash + 1)) : null;
            return Optional.of(new Target.Dialogue(TbId.parse(id, TbId.DEFAULT_NAMESPACE), inlineNode != null ? inlineNode : node));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Optional<TbId> speakerId() {
        return parse(speaker);
    }

    public Optional<TbId> npcId() {
        return parse(npc);
    }

    private static Optional<TbId> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(TbId.parse(text, TbId.DEFAULT_NAMESPACE));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
