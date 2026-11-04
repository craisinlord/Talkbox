package com.craisinlord.talkbox.core.editor.json;

import java.util.Objects;

public record TextPatch(int offset, String before, String after) {
    public TextPatch {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
    }

    public String apply(String text) throws JsonEditException {
        if (!text.startsWith(before, offset)) {
            throw new JsonEditException("The text has changed");
        }
        return text.substring(0, offset) + after + text.substring(offset + before.length());
    }

    public TextPatch inverse() {
        return new TextPatch(offset, after, before);
    }
}
