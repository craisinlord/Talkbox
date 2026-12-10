package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;

sealed interface Node {
    Value evaluate(EvalContext ctx);

    record Literal(Value value) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return value;
        }
    }

    record Variable(VariableRef ref) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return ctx.variables().get(ref);
        }
    }

    record Not(Node operand) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(!operand.evaluate(ctx).asBoolean());
        }
    }

    record Negate(Node operand) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(-operand.evaluate(ctx).asNumber());
        }
    }

    record And(Node left, Node right) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(left.evaluate(ctx).asBoolean() && right.evaluate(ctx).asBoolean());
        }
    }

    record Or(Node left, Node right) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(left.evaluate(ctx).asBoolean() || right.evaluate(ctx).asBoolean());
        }
    }

    record Equality(Node left, Node right, boolean negated) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(ValueOps.equal(left.evaluate(ctx), right.evaluate(ctx)) != negated);
        }
    }

    record Relational(Node left, Node right, RelationalOp op) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return Value.of(op.accepts(ValueOps.compare(left.evaluate(ctx), right.evaluate(ctx))));
        }
    }

    record Arithmetic(Node left, Node right, ArithmeticOp op) implements Node {
        @Override
        public Value evaluate(EvalContext ctx) {
            return op.apply(left.evaluate(ctx), right.evaluate(ctx));
        }
    }

    final class Call implements Node {
        private final FunctionDefinition function;
        private final Node[] arguments;
        private final Value[] constantArguments;

        Call(FunctionDefinition function, Node[] arguments) {
            this.function = function;
            this.arguments = arguments;
            this.constantArguments = constants(arguments);
        }

        @Override
        public Value evaluate(EvalContext ctx) {
            Value[] values = constantArguments;
            if (values == null) {
                values = new Value[arguments.length];
                for (int i = 0; i < arguments.length; i++) {
                    values[i] = arguments[i].evaluate(ctx);
                }
            }
            Value result = function.body().apply(ctx, values);
            return result == null ? Value.ZERO : result;
        }

        java.util.List<Node> arguments() {
            return java.util.List.of(arguments);
        }

        String name() {
            return function.name();
        }

        private static Value[] constants(Node[] arguments) {
            Value[] values = new Value[arguments.length];
            for (int i = 0; i < arguments.length; i++) {
                if (!(arguments[i] instanceof Literal literal)) {
                    return null;
                }
                values[i] = literal.value();
            }
            return values;
        }
    }

    enum RelationalOp {
        LESS,
        LESS_EQUAL,
        GREATER,
        GREATER_EQUAL;

        boolean accepts(int comparison) {
            return switch (this) {
                case LESS -> comparison < 0;
                case LESS_EQUAL -> comparison <= 0;
                case GREATER -> comparison > 0;
                case GREATER_EQUAL -> comparison >= 0;
            };
        }
    }

    enum ArithmeticOp {
        ADD,
        SUBTRACT,
        MULTIPLY,
        DIVIDE,
        REMAINDER;

        Value apply(Value a, Value b) {
            return switch (this) {
                case ADD -> ValueOps.add(a, b);
                case SUBTRACT -> Value.of(a.asNumber() - b.asNumber());
                case MULTIPLY -> Value.of(a.asNumber() * b.asNumber());
                case DIVIDE -> ValueOps.divide(a, b);
                case REMAINDER -> ValueOps.remainder(a, b);
            };
        }
    }
}
