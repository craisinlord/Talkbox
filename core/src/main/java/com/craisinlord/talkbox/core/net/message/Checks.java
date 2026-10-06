package com.craisinlord.talkbox.core.net.message;

final class Checks {
    private Checks() {
    }

    static int seq(int seq) {
        return range(seq, 0, Integer.MAX_VALUE, "seq");
    }

    static int range(int value, int min, int max, String name) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " " + value + " outside " + min + ".." + max);
        }
        return value;
    }
}
