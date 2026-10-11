package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.expr.ValueOps;
import com.craisinlord.talkbox.core.api.Value;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public record Comparison(List<Clause> clauses) {
    public enum Operator {
        EQUALS("equals", "=="),
        NOT_EQUALS("not_equals", "!="),
        MIN("min", ">="),
        MAX("max", "<="),
        GREATER_THAN("greater_than", ">"),
        LESS_THAN("less_than", "<");

        private final String key;
        private final String symbol;

        Operator(String key, String symbol) {
            this.key = key;
            this.symbol = symbol;
        }

        public String key() {
            return key;
        }

        public String symbol() {
            return symbol;
        }

        public boolean isOrdering() {
            return this != EQUALS && this != NOT_EQUALS;
        }
    }

    public record Clause(Operator operator, Value operand) {
        public Clause {
            Objects.requireNonNull(operator, "operator");
            Objects.requireNonNull(operand, "operand");
        }

        public boolean test(Value actual) {
            switch (operator) {
                case EQUALS:
                    return ValueOps.equal(actual, operand);
                case NOT_EQUALS:
                    return !ValueOps.equal(actual, operand);
                default:
                    return test(actual.asNumber());
            }
        }

        public boolean test(double actual) {
            if (!operator.isOrdering() && operand instanceof Value.Text) {
                return test(Value.of(actual));
            }
            double expected = operand.asNumber();
            switch (operator) {
                case EQUALS:
                    return actual == expected;
                case NOT_EQUALS:
                    return actual != expected;
                case MIN:
                    return actual >= expected;
                case MAX:
                    return actual <= expected;
                case GREATER_THAN:
                    return actual > expected;
                default:
                    return actual < expected;
            }
        }

        public String describe() {
            return operator.symbol() + " " + LogicJson.describeValue(operand);
        }
    }

    public Comparison {
        clauses = List.copyOf(clauses);
        if (clauses.isEmpty()) {
            throw new IllegalArgumentException("A comparison needs at least one clause");
        }
    }

    public static Comparison of(Operator operator, double operand) {
        return new Comparison(List.of(new Clause(operator, Value.of(operand))));
    }

    public static Comparison atLeast(double operand) {
        return of(Operator.MIN, operand);
    }

    public static boolean isPresent(JsonObject obj) {
        for (Operator operator : Operator.values()) {
            if (JsonFields.has(obj, operator.key())) {
                return true;
            }
        }
        return false;
    }

    public static Comparison parse(JsonObject obj, ParseContext ctx) throws ContentException {
        List<Clause> clauses = new ArrayList<>();
        for (Operator operator : Operator.values()) {
            if (!JsonFields.has(obj, operator.key())) {
                continue;
            }
            ParseContext at = ctx.at(operator.key());
            Value operand = LogicJson.value(obj.get(operator.key()), at);
            if (operator.isOrdering() && !(operand instanceof Value.Num)) {
                throw at.fail("Expected a number for \"" + operator.key() + "\" but found " + obj.get(operator.key()));
            }
            clauses.add(new Clause(operator, operand));
        }
        if (clauses.isEmpty()) {
            throw ctx.fail("Missing comparison; use one of equals, not_equals, min, max, greater_than, less_than");
        }
        return new Comparison(clauses);
    }

    public boolean test(Value actual) {
        for (Clause clause : clauses) {
            if (!clause.test(actual)) {
                return false;
            }
        }
        return true;
    }

    public boolean test(double actual) {
        for (Clause clause : clauses) {
            if (!clause.test(actual)) {
                return false;
            }
        }
        return true;
    }

    public String describe() {
        return clauses.stream().map(Clause::describe).collect(Collectors.joining(" and "));
    }
}
