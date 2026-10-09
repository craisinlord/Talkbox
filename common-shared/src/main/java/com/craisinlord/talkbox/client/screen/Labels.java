package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.client.settings.Label;
import net.minecraft.network.chat.Component;

public final class Labels {
    private Labels() {}

    public static Component of(Label label) {
        return label.isLiteral() ? Component.literal(label.fallback())
                : Component.translatableWithFallback(label.key(), label.fallback());
    }
}
