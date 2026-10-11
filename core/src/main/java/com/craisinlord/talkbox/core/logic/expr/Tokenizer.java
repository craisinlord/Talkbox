package com.craisinlord.talkbox.core.logic.expr;

import java.util.ArrayList;
import java.util.List;

final class Tokenizer {
    private final String source;
    private final List<Token> tokens = new ArrayList<>();
    private int pos;

    private Tokenizer(String source) {
        this.source = source;
    }

    static List<Token> tokenize(String source) throws ExpressionSyntaxException {
        return new Tokenizer(source).run();
    }

    private List<Token> run() throws ExpressionSyntaxException {
        while (true) {
            skipWhitespace();
            if (pos >= source.length()) {
                tokens.add(new Token(TokenType.END, "", 0, pos + 1));
                return tokens;
            }
            char c = source.charAt(pos);
            if (isDigit(c) || c == '.' && isDigit(peek(1))) {
                number();
            } else if (c == '\'' || c == '"') {
                string(c);
            } else if (isIdentifierStart(c)) {
                identifier();
            } else {
                symbol(c);
            }
        }
    }

    private void skipWhitespace() {
        while (pos < source.length() && Character.isWhitespace(source.charAt(pos))) {
            pos++;
        }
    }

    private char peek(int offset) {
        int index = pos + offset;
        return index < source.length() ? source.charAt(index) : '\0';
    }

    private void number() throws ExpressionSyntaxException {
        int start = pos;
        while (isDigit(peek(0))) {
            pos++;
        }
        if (peek(0) == '.' && isDigit(peek(1))) {
            pos++;
            while (isDigit(peek(0))) {
                pos++;
            }
        }
        if (isIdentifierStart(peek(0))) {
            throw new ExpressionSyntaxException("Unexpected character '" + peek(0) + "' after number", pos + 1);
        }
        String text = source.substring(start, pos);
        tokens.add(new Token(TokenType.NUMBER, text, Double.parseDouble(text), start + 1));
    }

    private void string(char quote) throws ExpressionSyntaxException {
        int start = pos;
        pos++;
        StringBuilder value = new StringBuilder();
        while (pos < source.length()) {
            char c = source.charAt(pos++);
            if (c == quote) {
                tokens.add(new Token(TokenType.STRING, value.toString(), 0, start + 1));
                return;
            }
            if (c == '\\' && pos < source.length()) {
                char escaped = source.charAt(pos++);
                value.append(escaped == 'n' ? '\n' : escaped == 't' ? '\t' : escaped);
            } else {
                value.append(c);
            }
        }
        throw new ExpressionSyntaxException("Unterminated string", start + 1);
    }

    private void identifier() {
        int start = pos;
        while (pos < source.length() && isIdentifierPart(source.charAt(pos))) {
            pos++;
        }
        String text = source.substring(start, pos);
        TokenType type = text.equals("true") ? TokenType.TRUE : text.equals("false") ? TokenType.FALSE : TokenType.IDENTIFIER;
        tokens.add(new Token(type, text, 0, start + 1));
    }

    private void symbol(char c) throws ExpressionSyntaxException {
        int column = pos + 1;
        char next = peek(1);
        switch (c) {
            case '(' -> single(TokenType.LEFT_PAREN, "(", column);
            case ')' -> single(TokenType.RIGHT_PAREN, ")", column);
            case ',' -> single(TokenType.COMMA, ",", column);
            case '+' -> single(TokenType.PLUS, "+", column);
            case '-' -> single(TokenType.MINUS, "-", column);
            case '*' -> single(TokenType.STAR, "*", column);
            case '/' -> single(TokenType.SLASH, "/", column);
            case '%' -> single(TokenType.PERCENT, "%", column);
            case '!' -> {
                if (next == '=') {
                    pair(TokenType.NOT_EQUAL, "!=", column);
                } else {
                    single(TokenType.BANG, "!", column);
                }
            }
            case '<' -> {
                if (next == '=') {
                    pair(TokenType.LESS_EQUAL, "<=", column);
                } else {
                    single(TokenType.LESS, "<", column);
                }
            }
            case '>' -> {
                if (next == '=') {
                    pair(TokenType.GREATER_EQUAL, ">=", column);
                } else {
                    single(TokenType.GREATER, ">", column);
                }
            }
            case '=' -> doubled(next, '=', TokenType.EQUAL, "==", column);
            case '&' -> doubled(next, '&', TokenType.AND, "&&", column);
            case '|' -> doubled(next, '|', TokenType.OR, "||", column);
            default -> throw new ExpressionSyntaxException("Unexpected character '" + c + "'", column);
        }
    }

    private void doubled(char next, char expected, TokenType type, String text, int column) throws ExpressionSyntaxException {
        if (next != expected) {
            throw new ExpressionSyntaxException("Expected '" + text + "'", column);
        }
        pair(type, text, column);
    }

    private void single(TokenType type, String text, int column) {
        tokens.add(new Token(type, text, 0, column));
        pos++;
    }

    private void pair(TokenType type, String text, int column) {
        tokens.add(new Token(type, text, 0, column));
        pos += 2;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isIdentifierStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isIdentifierPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '.';
    }
}
