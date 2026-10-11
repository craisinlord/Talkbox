package com.craisinlord.talkbox.core.logic.expr;

public final class ExpressionSyntaxException extends Exception {
    private final String reason;
    private final int column;

    public ExpressionSyntaxException(String reason, int column) {
        super("column " + column + ": " + reason);
        this.reason = reason;
        this.column = column;
    }

    public String reason() {
        return reason;
    }

    public int column() {
        return column;
    }
}
