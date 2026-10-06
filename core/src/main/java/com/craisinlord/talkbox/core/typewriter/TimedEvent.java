package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.text.StyledText;

import java.util.Objects;

public record TimedEvent(StyledText.Event event, int timeMs) {
    public TimedEvent {
        Objects.requireNonNull(event, "event");
        if (timeMs < 0) {
            throw new IllegalArgumentException("timeMs cannot be negative");
        }
    }

    public String tag() {
        return event.tag();
    }

    public int index() {
        return event.index();
    }
}
