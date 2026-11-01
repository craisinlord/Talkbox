package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.trade.currency.CurrencyIds;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public final class CurrencyActions {
    private CurrencyActions() {}

    public record Transfer(TbId currency, long amount, boolean give) implements Action {
        public Transfer {
            Objects.requireNonNull(currency, "currency");
            if (amount < 1L) {
                throw new IllegalArgumentException("amount must be positive");
            }
        }

        @Override
        public ActionResult execute(ActionContext ctx) {
            Optional<CurrencyProvider> provider = CurrencyRegistry.GLOBAL.available(currency);
            try {
                if (provider.isPresent() && give) {
                    provider.get().deposit(ctx, amount);
                } else if (provider.isPresent()) {
                    provider.get().withdraw(ctx, amount);
                }
            } catch (RuntimeException | LinkageError ignored) {
                return ActionResult.done();
            }
            return ActionResult.done();
        }

        @Override
        public String describe() {
            return (give ? "Give " : "Take ") + amount + " " + currency;
        }
    }

    public static ActionFactory fixed(TbId currency, boolean give) {
        return (json, ctx) -> transfer(currency, JsonFields.objectOrEmpty(json, ctx), give, ctx);
    }

    public static ActionFactory generic(boolean give) {
        return (json, ctx) -> {
            JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
            return transfer(currencyId(obj, ctx), obj, give, ctx);
        };
    }

    static TbId currencyId(JsonObject obj, ParseContext ctx) throws ContentException {
        String raw = JsonFields.requireToken(obj, "currency", ctx);
        if (raw.equals(CurrencyIds.ANTCOINS_SHORTHAND)) {
            return CurrencyIds.ANTCOINS;
        }
        return JsonFields.parseId(raw, TbId.DEFAULT_NAMESPACE, ctx.at("currency"));
    }

    static void noteMissing(TbId currency, ParseContext ctx, String consequence) {
        if (!CurrencyRegistry.GLOBAL.contains(currency)) {
            ctx.info("Currency " + currency + " is not available, so this " + consequence);
        }
    }

    private static Transfer transfer(TbId currency, JsonObject obj, boolean give, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "amount")) {
            throw JsonFields.missing("amount", ctx);
        }
        long amount = JsonFields.optLong(obj, "amount", -1L, ctx);
        if (amount < 1L) {
            throw ctx.at("amount").fail("Expected a positive amount but found " + amount);
        }
        noteMissing(currency, ctx, "action does nothing");
        return new Transfer(currency, amount, give);
    }
}
