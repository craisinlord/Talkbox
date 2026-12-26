package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.api.Value;

public final class ValueOps {
    private ValueOps() {}

    public static boolean equal(Value a, Value b) {
        boolean aText = a instanceof Value.Text;
        boolean bText = b instanceof Value.Text;
        if (aText && bText) {
            return a.asString().equals(b.asString());
        }
        if (aText || bText) {
            Value text = aText ? a : b;
            Value other = aText ? b : a;
            if (other instanceof Value.Bool) {
                return text.asBoolean() == other.asBoolean();
            }
            return isNumeric(text.asString()) && text.asNumber() == other.asNumber();
        }
        return a.asNumber() == b.asNumber();
    }

    public static int compare(Value a, Value b) {
        if (a instanceof Value.Text && b instanceof Value.Text) {
            return Integer.signum(a.asString().compareTo(b.asString()));
        }
        double left = a.asNumber();
        double right = b.asNumber();
        return left == right ? 0 : Double.compare(left, right);
    }

    public static Value add(Value a, Value b) {
        if (a instanceof Value.Text || b instanceof Value.Text) {
            return Value.of(a.asString() + b.asString());
        }
        return Value.of(a.asNumber() + b.asNumber());
    }

    public static Value divide(Value a, Value b) {
        double divisor = b.asNumber();
        return divisor == 0 ? Value.ZERO : Value.of(a.asNumber() / divisor);
    }

    public static Value remainder(Value a, Value b) {
        double divisor = b.asNumber();
        return divisor == 0 ? Value.ZERO : Value.of(a.asNumber() % divisor);
    }

    public static boolean isNumeric(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        try {
            Double.parseDouble(trimmed);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
