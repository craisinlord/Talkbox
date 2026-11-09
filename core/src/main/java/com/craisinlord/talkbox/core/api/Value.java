package com.craisinlord.talkbox.core.api;

public sealed interface Value {
    Value ZERO = new Num(0);
    Value TRUE = new Bool(true);
    Value FALSE = new Bool(false);
    Value EMPTY = new Text("");

    record Num(double value) implements Value {
        @Override
        public String asString() {
            return value == Math.rint(value) && !Double.isInfinite(value) ? Long.toString((long) value) : Double.toString(value);
        }

        @Override
        public double asNumber() {
            return value;
        }

        @Override
        public boolean asBoolean() {
            return value != 0;
        }
    }

    record Bool(boolean value) implements Value {
        @Override
        public String asString() {
            return Boolean.toString(value);
        }

        @Override
        public double asNumber() {
            return value ? 1 : 0;
        }

        @Override
        public boolean asBoolean() {
            return value;
        }
    }

    record Text(String value) implements Value {
        @Override
        public String asString() {
            return value;
        }

        @Override
        public double asNumber() {
            try {
                return Double.parseDouble(value.trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        @Override
        public boolean asBoolean() {
            return !value.isEmpty() && !value.equalsIgnoreCase("false") && !value.equals("0");
        }
    }

    String asString();

    double asNumber();

    boolean asBoolean();

    static Value of(double value) {
        return new Num(value);
    }

    static Value of(boolean value) {
        return value ? TRUE : FALSE;
    }

    static Value of(String value) {
        return new Text(value);
    }
}
