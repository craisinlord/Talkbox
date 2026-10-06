package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.api.ContentProblems.Severity;
import java.util.Objects;

public record TextIssue(Severity severity, int column, String message) {
    public static final int NO_COLUMN = -1;

    public TextIssue {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(message, "message");
    }

    public static TextIssue error(int column, String message) {
        return new TextIssue(Severity.ERROR, column, message);
    }

    public static TextIssue warning(int column, String message) {
        return new TextIssue(Severity.WARNING, column, message);
    }

    public String describe() {
        return column < 0 ? message : "column " + column + ": " + message;
    }
}
