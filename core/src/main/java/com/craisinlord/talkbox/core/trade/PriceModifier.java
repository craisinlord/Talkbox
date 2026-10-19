package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;

public record PriceModifier(Condition condition, Op op, double value) {
    public enum Op {
        MULTIPLY,
        ADD
    }

    public PriceModifier {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(op, "op");
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite");
        }
        if (op == Op.MULTIPLY && value < 0) {
            throw new IllegalArgumentException("multiplier must not be negative");
        }
    }

    public static PriceModifier multiply(Condition condition, double multiplier) {
        return new PriceModifier(condition, Op.MULTIPLY, multiplier);
    }

    public static PriceModifier add(Condition condition, double amount) {
        return new PriceModifier(condition, Op.ADD, amount);
    }

    public double apply(double price) {
        return op == Op.MULTIPLY ? price * value : price + value;
    }
}
