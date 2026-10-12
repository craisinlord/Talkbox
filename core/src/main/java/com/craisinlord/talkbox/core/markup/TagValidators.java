package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.client.camera.CameraSide;
import com.craisinlord.talkbox.core.sequence.Easing;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Predicate;

public final class TagValidators {
    private TagValidators() {
    }

    public static TagValidator all(TagValidator... validators) {
        TagValidator combined = TagValidator.none();
        for (TagValidator validator : validators) {
            combined = combined.and(validator);
        }
        return combined;
    }

    public static TagValidator numberValue(double min, double max) {
        return (value, attributes) -> checkNumber("value", value, min, max);
    }

    public static TagValidator numberAttribute(String attribute, double min, double max) {
        return (value, attributes) -> checkNumber("attribute '" + attribute + "'", attributes.get(attribute), min, max);
    }

    public static TagValidator booleanAttribute(String attribute) {
        return (value, attributes) -> {
            String raw = attributes.get(attribute);
            if (raw == null || MarkupValues.isBoolean(raw)) {
                return Optional.empty();
            }
            return Optional.of("Attribute '" + attribute + "' must be true or false, got '" + raw + "'");
        };
    }

    public static TagValidator easingAttribute(String attribute) {
        return (value, attributes) -> {
            String raw = attributes.get(attribute);
            if (raw == null || Easing.byKey(raw).isPresent()) {
                return Optional.empty();
            }
            return Optional.of("Attribute '" + attribute + "' must be linear, ease_in, ease_out, ease_in_out or smooth, got '" + raw + "'");
        };
    }

    public static TagValidator sideAttribute(String attribute) {
        return (value, attributes) -> {
            String raw = attributes.get(attribute);
            if (raw == null || CameraSide.byKey(raw).isPresent()) {
                return Optional.empty();
            }
            return Optional.of("Attribute '" + attribute + "' must be right or left, got '" + raw + "'");
        };
    }

    public static TagValidator colorValue() {
        return valueMatching(MarkupValues::isColor, "a color (#rgb, #rrggbb, #aarrggbb or a color name)");
    }

    public static TagValidator gradientValue() {
        return (value, attributes) -> {
            if (value == null) {
                return Optional.empty();
            }
            String[] stops = value.split(",", -1);
            if (stops.length < 2) {
                return Optional.of("Gradient needs at least two comma-separated colors, got '" + value + "'");
            }
            for (String stop : stops) {
                if (!MarkupValues.isColor(stop.strip())) {
                    return Optional.of("Gradient stop '" + stop + "' is not a color");
                }
            }
            return Optional.empty();
        };
    }

    public static TagValidator resourceIdValue() {
        return valueMatching(MarkupValues::isResourceId, "a resource id like 'namespace:path'");
    }

    public static TagValidator resourceIdValueOrAttribute(String attribute) {
        return (value, attributes) -> {
            String attributeValue = attributes.get(attribute);
            if (value == null && attributeValue == null) {
                return Optional.of("Expected a value or a '" + attribute + "' attribute");
            }
            if (value != null && attributeValue != null) {
                return Optional.of("Give either a value or a '" + attribute + "' attribute, not both");
            }
            String id = value != null ? value : attributeValue;
            if (!MarkupValues.isResourceId(id)) {
                return Optional.of("'" + id + "' is not a resource id like 'namespace:path'");
            }
            return Optional.empty();
        };
    }

    public static TagValidator pauseValue() {
        return valueMatching(PauseValues::isPauseValue, "seconds (0.." + (int) PauseValues.MAX_SECONDS + ") or short, medium, long");
    }

    public static TagValidator variablePathValue() {
        return valueMatching(MarkupValues::isVariablePath, "a variable path like 'npc.times_talked'");
    }

    public static TagValidator valueMatching(Predicate<String> predicate, String expectation) {
        return (value, attributes) -> {
            if (value == null || predicate.test(value)) {
                return Optional.empty();
            }
            return Optional.of("Expected " + expectation + ", got '" + value + "'");
        };
    }

    private static Optional<String> checkNumber(String label, String raw, double min, double max) {
        if (raw == null) {
            return Optional.empty();
        }
        OptionalDouble number = MarkupValues.number(raw);
        if (number.isEmpty()) {
            return Optional.of("Expected a number for " + label + ", got '" + raw + "'");
        }
        double parsed = number.getAsDouble();
        if (parsed < min || parsed > max) {
            return Optional.of("Number for " + label + " must be within " + format(min) + ".." + format(max) + ", got " + raw);
        }
        return Optional.empty();
    }

    private static String format(double number) {
        return number == Math.rint(number) ? Long.toString((long) number) : Double.toString(number);
    }
}
