package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.integration.Currency;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;

record AddonCurrency(TbId id, Currency currency) implements CurrencyProvider {
    @Override
    public TextSource displayName() {
        try {
            String name = currency.displayName();
            return TextSource.literal(name == null ? id.path() : name);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CURRENCY, id, e);
            return TextSource.literal(id.path());
        }
    }

    @Override
    public boolean available() {
        try {
            return currency.available();
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CURRENCY, id, e);
            return false;
        }
    }

    @Override
    public long balance(EvalContext ctx) {
        try {
            return currency.balance(ctx.playerId());
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CURRENCY, id, e);
            return 0L;
        }
    }

    @Override
    public boolean withdraw(ActionContext ctx, long amount) {
        try {
            return currency.withdraw(ctx.playerId(), amount);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CURRENCY, id, e);
            return false;
        }
    }

    @Override
    public boolean deposit(ActionContext ctx, long amount) {
        try {
            return currency.deposit(ctx.playerId(), amount);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CURRENCY, id, e);
            return false;
        }
    }
}
