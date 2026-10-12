package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TextPacker {
    private final ValueResolver resolver;
    private final Map<String, TextValue> values = new LinkedHashMap<>();

    public TextPacker(ValueResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    public String pack(TextSource source) {
        if (source instanceof TextSource.Literal literal) {
            return inline(literal.text(), false);
        }
        if (source instanceof TextSource.Translated translated) {
            String markup = translated.fallback() == null ? "" : inline(translated.fallback(), true);
            for (String declared : translated.values()) {
                ValueTags.parse(declared).ifPresent(this::declare);
            }
            return markup;
        }
        return "";
    }

    public List<TextValue> values() {
        return List.copyOf(values.values());
    }

    private void declare(StyledText.Event event) {
        Localized value = resolver.resolve(event);
        if (value != null) {
            add(event, value);
        }
    }

    private String inline(String markup, boolean sendAll) {
        return MarkupSubstitution.apply(markup, event -> {
            Localized value = resolver.resolve(event);
            if (value == null) {
                return ValueTags.VAR.equals(event.tag()) ? event.attributes().getOrDefault(ValueTags.DEFAULT_ATTRIBUTE, "") : null;
            }
            boolean sent = (sendAll || value.isTranslated()) && add(event, value);
            return sent && value.isTranslated() ? null : value.text();
        });
    }

    private boolean add(StyledText.Event event, Localized value) {
        String tag = ValueTags.key(event);
        if (values.containsKey(tag)) {
            return true;
        }
        String key = value.key();
        if (values.size() >= TextValue.MAX_VALUES || tag.length() > TextValue.MAX_TAG_CHARS
                || key != null && key.length() > TextValue.MAX_KEY_CHARS) {
            return false;
        }
        values.put(tag, new TextValue(tag, Localized.clip(value.text(), TextValue.MAX_TEXT_CHARS), key));
        return true;
    }
}
