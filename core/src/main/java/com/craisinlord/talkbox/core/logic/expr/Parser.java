package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import java.util.ArrayList;
import java.util.List;

final class Parser {
    private static final int PREFIX_POWER = 70;
    private static final int MAX_DEPTH = 200;
    private static final int MAX_TOKENS = 4000;

    private final List<Token> tokens;
    private final FunctionRegistry functions;
    private int index;
    private int depth;

    private Parser(List<Token> tokens, FunctionRegistry functions) {
        this.tokens = tokens;
        this.functions = functions;
    }

    static Node parse(String source, FunctionRegistry functions) throws ExpressionSyntaxException {
        List<Token> tokens = Tokenizer.tokenize(source);
        if (tokens.get(0).type() == TokenType.END) {
            throw new ExpressionSyntaxException("Empty expression", tokens.get(0).column());
        }
        if (tokens.size() > MAX_TOKENS) {
            throw new ExpressionSyntaxException("The expression is too long", tokens.get(MAX_TOKENS).column());
        }
        Parser parser = new Parser(tokens, functions);
        Node root = parser.expression(0);
        Token trailing = parser.peek();
        if (trailing.type() != TokenType.END) {
            throw new ExpressionSyntaxException("Unexpected " + trailing.display(), trailing.column());
        }
        return root;
    }

    private Node expression(int rightPower) throws ExpressionSyntaxException {
        if (++depth > MAX_DEPTH) {
            throw new ExpressionSyntaxException("The expression is nested more than " + MAX_DEPTH + " levels deep", peek().column());
        }
        Node left = prefix();
        while (true) {
            Token operator = peek();
            int leftPower = infixPower(operator.type());
            if (leftPower <= rightPower) {
                depth--;
                return left;
            }
            index++;
            left = combine(operator, left, expression(leftPower));
        }
    }

    private Node prefix() throws ExpressionSyntaxException {
        Token token = next();
        switch (token.type()) {
            case NUMBER:
                return new Node.Literal(Value.of(token.number()));
            case STRING:
                return new Node.Literal(Value.of(token.text()));
            case TRUE:
                return new Node.Literal(Value.TRUE);
            case FALSE:
                return new Node.Literal(Value.FALSE);
            case BANG:
                return new Node.Not(expression(PREFIX_POWER));
            case MINUS:
                return new Node.Negate(expression(PREFIX_POWER));
            case LEFT_PAREN: {
                Node inner = expression(0);
                expect(TokenType.RIGHT_PAREN, "Expected ')'");
                return inner;
            }
            case IDENTIFIER:
                return peek().type() == TokenType.LEFT_PAREN ? call(token) : variable(token);
            default:
                throw new ExpressionSyntaxException("Unexpected " + token.display(), token.column());
        }
    }

    private Node call(Token name) throws ExpressionSyntaxException {
        FunctionDefinition function = functions.find(name.text())
                .orElseThrow(() -> new ExpressionSyntaxException("Unknown function '" + name.text() + "'", name.column()));
        index++;
        List<Node> arguments = new ArrayList<>();
        if (peek().type() != TokenType.RIGHT_PAREN) {
            do {
                arguments.add(argument(function));
            } while (accept(TokenType.COMMA));
        }
        expect(TokenType.RIGHT_PAREN, "Expected ',' or ')' in call to '" + name.text() + "'");
        if (!function.acceptsArity(arguments.size())) {
            throw new ExpressionSyntaxException("Function '" + name.text() + "' takes " + function.arityDescription()
                    + " but got " + arguments.size(), name.column());
        }
        return new Node.Call(function, arguments.toArray(new Node[0]));
    }

    private Node argument(FunctionDefinition function) throws ExpressionSyntaxException {
        Node argument = expression(0);
        if (function.acceptsReferences() && argument instanceof Node.Variable variable) {
            return new Node.Literal(Value.of(variable.ref().toString()));
        }
        return argument;
    }

    private Node variable(Token token) throws ExpressionSyntaxException {
        String text = token.text();
        int dot = text.indexOf('.');
        VariableScope scope = dot > 0 ? VariableScope.byPrefix(text.substring(0, dot)).orElse(null) : null;
        if (scope == null) {
            throw new ExpressionSyntaxException("Unknown name '" + text
                    + "'; variables start with player., npc., team., village., global. or session.", token.column());
        }
        String name = text.substring(dot + 1);
        if (!VariableRef.isValidName(name) || name.startsWith(".") || name.endsWith(".")) {
            throw new ExpressionSyntaxException("Invalid variable name '" + text + "'", token.column());
        }
        return new Node.Variable(new VariableRef(scope, name));
    }

    private static Node combine(Token operator, Node left, Node right) throws ExpressionSyntaxException {
        switch (operator.type()) {
            case OR:
                return new Node.Or(left, right);
            case AND:
                return new Node.And(left, right);
            case EQUAL:
                return new Node.Equality(left, right, false);
            case NOT_EQUAL:
                return new Node.Equality(left, right, true);
            case LESS:
                return new Node.Relational(left, right, Node.RelationalOp.LESS);
            case LESS_EQUAL:
                return new Node.Relational(left, right, Node.RelationalOp.LESS_EQUAL);
            case GREATER:
                return new Node.Relational(left, right, Node.RelationalOp.GREATER);
            case GREATER_EQUAL:
                return new Node.Relational(left, right, Node.RelationalOp.GREATER_EQUAL);
            case PLUS:
                return new Node.Arithmetic(left, right, Node.ArithmeticOp.ADD);
            case MINUS:
                return new Node.Arithmetic(left, right, Node.ArithmeticOp.SUBTRACT);
            case STAR:
                return new Node.Arithmetic(left, right, Node.ArithmeticOp.MULTIPLY);
            case SLASH:
                return new Node.Arithmetic(left, right, Node.ArithmeticOp.DIVIDE);
            case PERCENT:
                return new Node.Arithmetic(left, right, Node.ArithmeticOp.REMAINDER);
            default:
                throw new ExpressionSyntaxException("Unexpected " + operator.display(), operator.column());
        }
    }

    private static int infixPower(TokenType type) {
        switch (type) {
            case OR:
                return 10;
            case AND:
                return 20;
            case EQUAL:
            case NOT_EQUAL:
                return 30;
            case LESS:
            case LESS_EQUAL:
            case GREATER:
            case GREATER_EQUAL:
                return 40;
            case PLUS:
            case MINUS:
                return 50;
            case STAR:
            case SLASH:
            case PERCENT:
                return 60;
            default:
                return 0;
        }
    }

    private Token peek() {
        return tokens.get(index);
    }

    private Token next() {
        Token token = tokens.get(index);
        if (token.type() != TokenType.END) {
            index++;
        }
        return token;
    }

    private boolean accept(TokenType type) {
        if (peek().type() == type) {
            index++;
            return true;
        }
        return false;
    }

    private void expect(TokenType type, String message) throws ExpressionSyntaxException {
        Token token = peek();
        if (token.type() != type) {
            throw new ExpressionSyntaxException(message + " but found " + token.display(), token.column());
        }
        index++;
    }
}
