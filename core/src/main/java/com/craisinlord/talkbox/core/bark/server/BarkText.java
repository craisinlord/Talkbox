package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.server.ContextValues;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;

public final class BarkText {
    private BarkText() {}

    public static String translateKey(TextSource text) {
        if (text instanceof TextSource.Translated translated && !translated.key().isEmpty()) {
            return translated.key();
        }
        return null;
    }

    public static ValueResolver resolver(EvalContext ctx, Localized npcName) {
        return ContextValues.of(ctx, ctx::playerName, () -> npcName);
    }

    public static int plainLength(String markup, List<TextValue> values) {
        return MarkupParser.lenient().parse(ValueTags.fill(markup, values, (key, fallback) -> fallback)).text().length();
    }

    public static String clip(String text, int maxChars) {
        return Localized.clip(text, maxChars);
    }
}
