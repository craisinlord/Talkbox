package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record TextSlot(Kind kind, TbId dialogue, String node, String key) {
    public enum Kind {
        LINE, PROMPT, CHOICE, HINT;

        public boolean inList() {
            return this != PROMPT;
        }
    }

    public TextSlot {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(dialogue, "dialogue");
        Objects.requireNonNull(node, "node");
        key = key == null ? "" : key;
    }

    public static TextSlot line(TbId dialogue, String node, String key) {
        return new TextSlot(Kind.LINE, dialogue, node, key);
    }

    public static TextSlot prompt(TbId dialogue, String node) {
        return new TextSlot(Kind.PROMPT, dialogue, node, "");
    }

    public static TextSlot choice(TbId dialogue, String node, String key) {
        return new TextSlot(Kind.CHOICE, dialogue, node, key);
    }

    public static TextSlot hint(TbId dialogue, String node, String key) {
        return new TextSlot(Kind.HINT, dialogue, node, key);
    }

    @Override
    public String toString() {
        return dialogue + "#" + node + (key.isEmpty() ? "" : ":" + key) + (kind == Kind.PROMPT ? " prompt" : kind == Kind.HINT ? " hint" : "");
    }
}
