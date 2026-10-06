package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.TbId;

public final class Failures {
    private static final String LENIENT_HINT = "Use JsonReader.setLenient(true) to accept malformed JSON";

    private Failures() {}

    public static String location(ContentException e, TbId file) {
        String location = e.location();
        if (location == null) {
            return "";
        }
        String prefix = file.toString();
        if (location.equals(prefix)) {
            return "";
        }
        return location.startsWith(prefix + " ") ? location.substring(prefix.length() + 1) : location;
    }

    public static String message(ContentException e) {
        String message = e.getMessage();
        String location = e.location();
        if (location != null && !location.isEmpty() && message.startsWith(location + ": ")) {
            return message.substring(location.length() + 2);
        }
        return message;
    }

    public static String json(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
        return message.startsWith(LENIENT_HINT) ? "Malformed JSON" + message.substring(LENIENT_HINT.length()) : message;
    }

    public static String unexpected(RuntimeException e) {
        return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
    }
}
