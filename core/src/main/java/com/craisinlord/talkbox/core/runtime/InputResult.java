package com.craisinlord.talkbox.core.runtime;

import java.util.Objects;

public record InputResult(Rejection rejection, String detail) {
    public enum Rejection {
        SESSION_ENDED,
        STALE_SEQ,
        FUTURE_SEQ,
        WRONG_STATE,
        UNKNOWN_CHOICE,
        CHOICE_UNAVAILABLE,
        TEXT_TOO_LONG,
        NOT_ENOUGH_ITEMS
    }

    public static final InputResult ACCEPTED = new InputResult(null, "");

    public InputResult {
        detail = detail == null ? "" : detail;
    }

    public static InputResult rejected(Rejection rejection, String detail) {
        return new InputResult(Objects.requireNonNull(rejection, "rejection"), detail);
    }

    public boolean recoverable() {
        return rejection == Rejection.CHOICE_UNAVAILABLE || rejection == Rejection.TEXT_TOO_LONG || rejection == Rejection.NOT_ENOUGH_ITEMS;
    }

    public boolean accepted() {
        return rejection == null;
    }
}
