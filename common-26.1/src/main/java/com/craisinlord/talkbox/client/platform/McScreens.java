package com.craisinlord.talkbox.client.platform;

import java.net.URI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;

public final class McScreens {
    private McScreens() {}

    public static Screen current() {
        return Minecraft.getInstance().screen;
    }

    public static void open(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    public static void openLink(URI address) {
        Util.getPlatform().openUri(address);
    }

    public static ToastManager toasts() {
        return Minecraft.getInstance().getToastManager();
    }

    public static boolean hudHidden() {
        return Minecraft.getInstance().options.hideGui;
    }
}
