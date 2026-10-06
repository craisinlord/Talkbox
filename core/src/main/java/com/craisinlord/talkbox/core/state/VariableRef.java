package com.craisinlord.talkbox.core.state;

import java.util.Objects;

public record VariableRef(VariableScope scope, String name) {
    public VariableRef {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(name, "name");
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Invalid variable name '" + name + "'");
        }
    }

    public static VariableRef parse(String text, VariableScope defaultScope) {
        int dot = text.indexOf('.');
        if (dot > 0) {
            VariableScope scope = VariableScope.byPrefix(text.substring(0, dot)).orElse(null);
            if (scope != null) {
                return new VariableRef(scope, text.substring(dot + 1));
            }
        }
        return new VariableRef(defaultScope, text);
    }

    public static boolean isValidName(String name) {
        if (name.isEmpty()) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '.' || c == '-' || c == ':' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return scope.prefix() + "." + name;
    }
}
