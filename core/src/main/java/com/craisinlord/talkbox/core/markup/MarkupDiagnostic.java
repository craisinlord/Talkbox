package com.craisinlord.talkbox.core.markup;

import java.util.Objects;

public record MarkupDiagnostic(Severity severity, int column, String message) {
    public enum Severity {
        WARNING,
        ERROR
    }

    public MarkupDiagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(message, "message");
        if (column < 1) {
            throw new IllegalArgumentException("Columns are 1-based, got " + column);
        }
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    @Override
    public String toString() {
        return severity + " at column " + column + ": " + message;
    }
}
