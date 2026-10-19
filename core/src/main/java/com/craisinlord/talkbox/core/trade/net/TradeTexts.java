package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;

@FunctionalInterface
public interface TradeTexts {
    TradeTexts PLAIN = TradeTexts::plain;

    String text(TextSource source);

    default List<TextValue> values() {
        return List.of();
    }

    default String translateKey(TextSource source) {
        if (source instanceof TextSource.Translated translated && !translated.key().isEmpty()) {
            return TradeNetLimits.clip(translated.key(), TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
        return null;
    }

    static String plain(TextSource source) {
        return source == null ? "" : source.localized().text();
    }

    static TradeTexts packed(TextPacker packer) {
        return new TradeTexts() {
            @Override
            public String text(TextSource source) {
                String markup = packer.pack(source);
                return markup.isEmpty() ? plain(source) : markup;
            }

            @Override
            public List<TextValue> values() {
                return packer.values();
            }
        };
    }
}
