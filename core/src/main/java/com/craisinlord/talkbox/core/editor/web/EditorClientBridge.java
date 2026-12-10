package com.craisinlord.talkbox.core.editor.web;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class EditorClientBridge {
    private static final AtomicReference<Runnable> RELOAD = new AtomicReference<>();

    private EditorClientBridge() {}

    public static void install(Runnable reload) {
        RELOAD.set(Objects.requireNonNull(reload, "reload"));
    }

    public static boolean reloadResources() {
        Runnable reload = RELOAD.get();
        if (reload == null) return false;
        reload.run();
        return true;
    }
}
