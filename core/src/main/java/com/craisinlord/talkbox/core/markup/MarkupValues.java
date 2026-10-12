package com.craisinlord.talkbox.core.markup;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

public final class MarkupValues {
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)");
    private static final Pattern INTEGER = Pattern.compile("[+-]?\\d{1,9}");
    private static final Pattern HEX_COLOR = Pattern.compile("#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");
    private static final Pattern COLOR_NAME = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern RESOURCE_ID = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
    private static final Pattern VARIABLE_PATH = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*");

    private MarkupValues() {
    }

    public static OptionalDouble number(String value) {
        if (value == null || !DECIMAL.matcher(value).matches()) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(Double.parseDouble(value));
    }

    public static double numberOr(String value, double fallback) {
        OptionalDouble parsed = number(value);
        return parsed.isPresent() ? parsed.getAsDouble() : fallback;
    }

    public static boolean isInteger(String value) {
        return value != null && INTEGER.matcher(value).matches();
    }

    public static boolean isBoolean(String value) {
        return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
    }

    public static boolean isTrue(String value) {
        return "true".equalsIgnoreCase(value);
    }

    public static boolean isColor(String value) {
        return value != null && (HEX_COLOR.matcher(value).matches() || COLOR_NAME.matcher(value.toLowerCase(Locale.ROOT)).matches());
    }

    public static boolean isResourceId(String value) {
        return value != null && RESOURCE_ID.matcher(value).matches();
    }

    public static boolean isVariablePath(String value) {
        return value != null && VARIABLE_PATH.matcher(value).matches();
    }
}
