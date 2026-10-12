package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BinaryOperator;

public final class ValueTags {
    public static final String PLAYER = "player";
    public static final String NPC = "npc";
    public static final String VAR = "var";
    public static final String DEFAULT_ATTRIBUTE = "default";

    private ValueTags() {}

    public static String key(StyledText.Event event) {
        boolean variable = VAR.equals(event.tag());
        StringBuilder key = new StringBuilder(event.tag());
        if (event.value() != null && !event.value().isBlank()) {
            key.append('=').append(variable ? variable(event.value().trim()) : event.value().trim());
        }
        new TreeMap<>(event.attributes()).forEach((name, value) -> {
            if (!variable || !DEFAULT_ATTRIBUTE.equals(name)) {
                key.append(' ').append(name).append('=').append(value);
            }
        });
        return key.toString();
    }

    public static Optional<StyledText.Event> parse(String declared) {
        String body = declared.strip();
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1).strip();
        }
        if (body.endsWith("/")) {
            body = body.substring(0, body.length() - 1).strip();
        }
        if (body.isEmpty() || body.indexOf('[') >= 0 || body.indexOf(']') >= 0) {
            return Optional.empty();
        }
        StyledText.Event[] found = new StyledText.Event[1];
        MarkupResult result = MarkupParser.strict().parse("[" + body + "/]", event -> {
            found[0] = event;
            return "";
        });
        return result.hasErrors() ? Optional.empty() : Optional.ofNullable(found[0]);
    }

    public static String fill(String markup, List<TextValue> values, BinaryOperator<String> translator) {
        if (values.isEmpty() || markup.indexOf('[') < 0) {
            return markup;
        }
        Map<String, Localized> byTag = new HashMap<>();
        values.forEach(value -> byTag.put(value.tag(), value.localized()));
        return MarkupSubstitution.apply(markup, event -> {
            Localized value = byTag.get(key(event));
            return value == null ? null : value.resolve(translator);
        });
    }

    public static String localize(BinaryOperator<String> translator, String key, String markup, List<TextValue> values) {
        return fill(Localized.resolve(translator, key, markup), values, translator);
    }

    private static String variable(String name) {
        try {
            return VariableRef.parse(name, VariableScope.PLAYER).toString();
        } catch (IllegalArgumentException e) {
            return name;
        }
    }
}
