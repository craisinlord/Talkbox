package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public record CurrencyCondition(TbId currency, Comparison comparison) implements Condition {
    public CurrencyCondition {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static ConditionFactory fixed(TbId currency) {
        return (json, ctx) -> parse(currency, JsonFields.objectOrEmpty(json, ctx), ctx);
    }

    public static CurrencyCondition parseGeneric(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return parse(CurrencyActions.currencyId(obj, ctx), obj, ctx);
    }

    private static CurrencyCondition parse(TbId currency, JsonObject obj, ParseContext ctx) throws ContentException {
        Comparison comparison = Comparison.parse(obj, ctx);
        CurrencyActions.noteMissing(currency, ctx, "condition is always false");
        return new CurrencyCondition(currency, comparison);
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<CurrencyProvider> provider = CurrencyRegistry.GLOBAL.available(currency);
        if (provider.isEmpty()) {
            return false;
        }
        try {
            return comparison.test((double) provider.get().balance(ctx));
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    @Override
    public String describe() {
        return "Requires " + currency + " balance " + comparison.describe();
    }
}
