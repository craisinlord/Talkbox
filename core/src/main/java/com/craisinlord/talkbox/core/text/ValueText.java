package com.craisinlord.talkbox.core.text;

import com.craisinlord.talkbox.core.api.Value;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class ValueText {
    private static final int DECIMALS = 9;
    private static final MathContext PRECISION = new MathContext(15, RoundingMode.HALF_EVEN);

    private ValueText() {}

    public static String of(Value value) {
        return value instanceof Value.Num num ? number(num.value()) : value.asString();
    }

    public static String number(double value) {
        if (value == Math.rint(value) || !Double.isFinite(value)) {
            return Value.of(value).asString();
        }
        return new BigDecimal(value).setScale(DECIMALS, RoundingMode.HALF_EVEN).round(PRECISION).stripTrailingZeros().toPlainString();
    }
}
