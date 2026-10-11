package com.craisinlord.talkbox.core.logic.expr;

record Token(TokenType type, String text, double number, int column) {
    String display() {
        if (type == TokenType.END) {
            return "end of expression";
        }
        if (type == TokenType.STRING) {
            return "string '" + text + "'";
        }
        return "'" + text + "'";
    }
}
