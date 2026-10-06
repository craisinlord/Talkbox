package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.text.Localized;
import java.util.List;
import java.util.Objects;

public sealed interface TextSource {
    TextSource EMPTY = new Literal("");

    record Literal(String text) implements TextSource {
        public Literal {
            Objects.requireNonNull(text, "text");
        }
    }

    record Translated(String key, String fallback, List<String> values) implements TextSource {
        public Translated {
            Objects.requireNonNull(key, "key");
            values = values == null ? List.of() : List.copyOf(values);
        }

        public Translated(String key, String fallback) {
            this(key, fallback, List.of());
        }
    }

    static TextSource literal(String text) {
        return new Literal(text);
    }

    static TextSource translated(String key, String fallback) {
        return new Translated(key, fallback);
    }

    default boolean isEmpty() {
        return this instanceof Literal literal && literal.text().isEmpty();
    }

    default Localized localized() {
        if (this instanceof Literal literal) {
            return Localized.plain(literal.text());
        }
        Translated translated = (Translated) this;
        return new Localized(translated.fallback() != null ? translated.fallback() : translated.key(), translated.key());
    }
}
