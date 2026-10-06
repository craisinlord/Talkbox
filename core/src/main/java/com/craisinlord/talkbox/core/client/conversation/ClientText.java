package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;

final class ClientText {
    private ClientText() {
    }

    static String resolve(ClientPlatform platform, TextSource source) {
        return source == null ? "" : source.localized().resolve(platform::translate);
    }

    static String name(ClientPlatform platform, String key, String name) {
        return name == null ? null : Localized.resolve(platform::translate, key, name);
    }

    static String lineSource(ClientPlatform platform, String translateKey, String markup, List<TextValue> values) {
        return ValueTags.localize(platform::translate, translateKey, markup, values);
    }
}
