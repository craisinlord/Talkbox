package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.text.Localized;

final class Texts {
    private Texts() {}

    static String plain(TextSource source) {
        return source == null ? "" : source.localized().text();
    }

    static String translateKey(TextSource source) {
        if (source instanceof TextSource.Translated translated && !translated.key().isEmpty()) {
            return clip(translated.key(), NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
        return null;
    }

    static String clip(String text, int maxChars) {
        return Localized.clip(text, maxChars);
    }

    static String clipKey(Localized text) {
        return Localized.clipKey(text.key(), NetLimits.MAX_TRANSLATE_KEY_CHARS);
    }

    static boolean passes(Condition condition, EvalContext ctx) {
        return passes(condition, ctx, false);
    }

    static boolean passes(Condition condition, EvalContext ctx, boolean onError) {
        if (condition == null) {
            return true;
        }
        try {
            return condition.test(ctx);
        } catch (RuntimeException e) {
            return onError;
        }
    }
}
