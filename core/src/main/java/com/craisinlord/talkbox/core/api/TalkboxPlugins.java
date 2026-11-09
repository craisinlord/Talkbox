package com.craisinlord.talkbox.core.api;

import com.craisinlord.talkbox.core.addon.AddonRegistrar;

public final class TalkboxPlugins {
    private TalkboxPlugins() {}

    public static void add(TalkboxPlugin plugin) {
        AddonRegistrar.install(plugin);
    }

    public static boolean isOpen() {
        return AddonRegistrar.isOpen();
    }
}
