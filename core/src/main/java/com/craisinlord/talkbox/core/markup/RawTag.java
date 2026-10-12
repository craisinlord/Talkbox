package com.craisinlord.talkbox.core.markup;

import java.util.Map;

record RawTag(Form form, String name, String value, Map<String, String> attributes, String problem, int start, int end) {
    enum Form {
        OPEN,
        SELF_CLOSING,
        CLOSE,
        CLOSE_ALL,
        BROKEN
    }

    static RawTag broken(String problem, int start, int end) {
        return new RawTag(Form.BROKEN, null, null, Map.of(), problem, start, end);
    }

    int column() {
        return start + 1;
    }

    boolean isOpener() {
        return form == Form.OPEN;
    }
}
