package com.craisinlord.talkbox.core.trade.currency;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;

public interface CurrencyProvider {
    TbId id();

    default TextSource displayName() {
        return TextSource.translated("talkbox.currency." + id().namespace() + "." + id().path().replace('/', '.'), id().path());
    }

    default boolean available() {
        return true;
    }

    long balance(EvalContext ctx);

    boolean withdraw(ActionContext ctx, long amount);

    boolean deposit(ActionContext ctx, long amount);
}
