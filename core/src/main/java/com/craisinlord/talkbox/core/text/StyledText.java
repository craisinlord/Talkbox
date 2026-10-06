package com.craisinlord.talkbox.core.text;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record StyledText(String text, List<Span> spans, List<Event> events) {
    public static final StyledText EMPTY = new StyledText("", List.of(), List.of());

    public StyledText {
        Objects.requireNonNull(text, "text");
        spans = List.copyOf(spans);
        events = List.copyOf(events);
        int length = text.length();
        for (Span span : spans) {
            if (span.end() > length) {
                throw new IllegalArgumentException("Span " + span.tag() + " ends at " + span.end() + " beyond text length " + length);
            }
        }
        for (Event event : events) {
            if (event.index() > length) {
                throw new IllegalArgumentException("Event " + event.tag() + " at " + event.index() + " beyond text length " + length);
            }
        }
    }

    public record Span(String tag, String value, Map<String, String> attributes, int start, int end) {
        public Span {
            Objects.requireNonNull(tag, "tag");
            attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
            if (start < 0 || end < start) {
                throw new IllegalArgumentException("Invalid span range " + start + ".." + end);
            }
        }

        public boolean covers(int index) {
            return index >= start && index < end;
        }
    }

    public record Event(String tag, String value, Map<String, String> attributes, int index) {
        public Event {
            Objects.requireNonNull(tag, "tag");
            attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
            if (index < 0) {
                throw new IllegalArgumentException("Invalid event index " + index);
            }
        }
    }

    public int length() {
        return text.length();
    }

    public static StyledText plain(String text) {
        return new StyledText(text, List.of(), List.of());
    }
}
