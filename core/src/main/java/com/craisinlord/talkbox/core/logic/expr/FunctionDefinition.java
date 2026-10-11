package com.craisinlord.talkbox.core.logic.expr;

import java.util.Objects;

public record FunctionDefinition(String name, int minArgs, int maxArgs, boolean acceptsReferences, ExpressionFunction body) {
    public FunctionDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(body, "body");
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Invalid function name '" + name + "'");
        }
        if (minArgs < 0 || maxArgs < minArgs) {
            throw new IllegalArgumentException("Invalid arity " + minArgs + ".." + maxArgs + " for function '" + name + "'");
        }
    }

    public boolean acceptsArity(int count) {
        return count >= minArgs && count <= maxArgs;
    }

    public String arityDescription() {
        if (minArgs == maxArgs) {
            return minArgs + (minArgs == 1 ? " argument" : " arguments");
        }
        return minArgs + " to " + maxArgs + " arguments";
    }

    public static boolean isValidName(String name) {
        if (name.isEmpty() || !(Character.isLetter(name.charAt(0)) || name.charAt(0) == '_')) {
            return false;
        }
        for (int i = 1; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_')) {
                return false;
            }
        }
        return true;
    }
}
