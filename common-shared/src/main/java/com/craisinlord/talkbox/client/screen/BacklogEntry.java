package com.craisinlord.talkbox.client.screen;

import java.util.Objects;

public record BacklogEntry(String speaker, int speakerColor, String text) {
    public BacklogEntry {
        Objects.requireNonNull(text, "text");
        speaker = speaker == null ? "" : speaker;
    }
}
