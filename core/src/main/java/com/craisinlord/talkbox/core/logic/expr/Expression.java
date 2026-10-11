package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public final class Expression {
    private final String source;
    private final Node root;
    private final int topLevelTerms;

    private Expression(String source, Node root) {
        this.source = source;
        this.root = root;
        this.topLevelTerms = countTerms(root);
    }

    public static Expression compile(String source) throws ExpressionSyntaxException {
        return compile(source, FunctionRegistry.standard());
    }

    public static Expression compile(String source, FunctionRegistry functions) throws ExpressionSyntaxException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(functions, "functions");
        return new Expression(source, Parser.parse(source, functions));
    }

    public String source() {
        return source;
    }

    public Value evaluate(EvalContext ctx) {
        return root.evaluate(ctx);
    }

    public boolean test(EvalContext ctx) {
        return root.evaluate(ctx).asBoolean();
    }

    public String evaluateToString(EvalContext ctx) {
        return root.evaluate(ctx).asString();
    }

    public int topLevelTerms() {
        return topLevelTerms;
    }

    public boolean isConstant() {
        return root instanceof Node.Literal;
    }

    public Set<VariableRef> variables() {
        Set<VariableRef> refs = new LinkedHashSet<>();
        collect(root, refs);
        return Collections.unmodifiableSet(refs);
    }

    private static void collect(Node node, Set<VariableRef> out) {
        if (node instanceof Node.Variable variable) {
            out.add(variable.ref());
        } else if (node instanceof Node.Not not) {
            collect(not.operand(), out);
        } else if (node instanceof Node.Negate negate) {
            collect(negate.operand(), out);
        } else if (node instanceof Node.And and) {
            collect(and.left(), out);
            collect(and.right(), out);
        } else if (node instanceof Node.Or or) {
            collect(or.left(), out);
            collect(or.right(), out);
        } else if (node instanceof Node.Equality equality) {
            collect(equality.left(), out);
            collect(equality.right(), out);
        } else if (node instanceof Node.Relational relational) {
            collect(relational.left(), out);
            collect(relational.right(), out);
        } else if (node instanceof Node.Arithmetic arithmetic) {
            collect(arithmetic.left(), out);
            collect(arithmetic.right(), out);
        } else if (node instanceof Node.Call call) {
            for (Node argument : call.arguments()) {
                collect(argument, out);
            }
        }
    }

    private static int countTerms(Node node) {
        if (node instanceof Node.And and) {
            return countTerms(and.left()) + countTerms(and.right());
        }
        return 1;
    }

    @Override
    public String toString() {
        return source;
    }
}
