package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.text.ValueText;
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
        return ValueText.of(root.evaluate(ctx));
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

    public Set<String> functions() {
        Set<String> names = new LinkedHashSet<>();
        collect(root, new LinkedHashSet<>(), names);
        return Collections.unmodifiableSet(names);
    }

    private static void collect(Node node, Set<VariableRef> out) {
        collect(node, out, new LinkedHashSet<>());
    }

    private static void collect(Node node, Set<VariableRef> out, Set<String> calls) {
        if (node instanceof Node.Variable variable) {
            out.add(variable.ref());
        } else if (node instanceof Node.Not not) {
            collect(not.operand(), out, calls);
        } else if (node instanceof Node.Negate negate) {
            collect(negate.operand(), out, calls);
        } else if (node instanceof Node.And and) {
            collect(and.left(), out, calls);
            collect(and.right(), out, calls);
        } else if (node instanceof Node.Or or) {
            collect(or.left(), out, calls);
            collect(or.right(), out, calls);
        } else if (node instanceof Node.Equality equality) {
            collect(equality.left(), out, calls);
            collect(equality.right(), out, calls);
        } else if (node instanceof Node.Relational relational) {
            collect(relational.left(), out, calls);
            collect(relational.right(), out, calls);
        } else if (node instanceof Node.Arithmetic arithmetic) {
            collect(arithmetic.left(), out, calls);
            collect(arithmetic.right(), out, calls);
        } else if (node instanceof Node.Call call) {
            calls.add(call.name());
            for (Node argument : call.arguments()) {
                collect(argument, out, calls);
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
