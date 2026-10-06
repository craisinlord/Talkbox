package com.craisinlord.talkbox.core.client.toast;

import com.craisinlord.talkbox.core.net.message.ShowToast;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import java.util.Objects;
import java.util.function.BooleanSupplier;

public final class PackToasts {
    private final ClientPlatform platform;
    private final BooleanSupplier enabled;

    public PackToasts(ClientPlatform platform, BooleanSupplier enabled) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.enabled = Objects.requireNonNull(enabled, "enabled");
    }

    public void show(ShowToast message) {
        if (!enabled.getAsBoolean()) {
            return;
        }
        platform.ui().showToast(keyOrText(message.titleKeyOrText()), keyOrText(message.subtitleKeyOrText()), message.icon());
    }

    private String keyOrText(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        String translated = platform.translate(value, value);
        return translated == null ? value : translated;
    }
}
