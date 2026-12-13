package com.craisinlord.talkbox.client.input;

import com.craisinlord.talkbox.core.client.input.ControllerAction;
import java.util.Objects;
import net.minecraft.network.chat.Component;

public final class ControllerSupport {
    public interface Provider {
        boolean active();

        Component glyph(ControllerAction action);

        default void tick() {}
    }

    public static final Provider NONE = new Provider() {
        @Override
        public boolean active() {
            return false;
        }

        @Override
        public Component glyph(ControllerAction action) {
            return Component.empty();
        }
    };

    private static volatile Provider provider = NONE;

    private ControllerSupport() {}

    public static void install(Provider value) {
        provider = Objects.requireNonNull(value, "value");
    }

    public static Provider get() {
        return provider;
    }

    public static boolean active() {
        try {
            return provider.active();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }
}
