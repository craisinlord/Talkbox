package com.craisinlord.talkbox.client;

import com.craisinlord.talkbox.client.core.CoreClientBridge;
import com.craisinlord.talkbox.client.resource.ClientContentReloadListener;
import com.craisinlord.talkbox.client.screen.SettingsScreen;
import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import org.slf4j.LoggerFactory;

public final class TalkboxClient {
    public static final String SETTINGS_COMMAND = "talkboxsettings";
    private static TalkboxClientState state;

    private TalkboxClient() {}

    public static synchronized void initClient() {
        if (state != null) {
            return;
        }
        TalkboxClientState created = new TalkboxClientState();
        CoreClientBridge.install(created);
        state = created;
        TalkboxNetwork.registerClientReceiver(TalkboxClient::onPayload);
        LoggerFactory.getLogger("Talkbox").info("Talkbox client initialized");
    }

    public static TalkboxClientState state() {
        return state;
    }

    public static Screen createSettingsScreen(Screen parent) {
        TalkboxClientState current = state;
        return current == null ? parent : new SettingsScreen(parent, current.controller(), current.screenServices());
    }

    public static Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

    public static void requestSettings() {
        if (state != null) {
            state.requestSettings();
        }
    }

    public static boolean ready() {
        return state != null;
    }

    public static void onClientTick() {
        if (state != null) {
            state.tick();
        }
    }

    public static void onRenderFrame(float partialTick) {
        if (state != null) {
            state.renderFrame(partialTick);
        }
    }

    public static void onRenderHud(GuiGraphics graphics) {
        if (state != null) {
            state.renderHud(graphics);
        }
    }

    public static void onRenderOverlays(GuiGraphics graphics) {
        if (state != null) {
            state.renderOverlays(graphics);
        }
    }

    public static void onRenderWorld(PoseStack viewPose) {
        if (state != null) {
            state.renderWorld(viewPose);
        }
    }

    public static void onDisconnect() {
        if (state != null) {
            state.reset();
        }
    }

    public static void onPayload(byte[] frame) {
        Minecraft.getInstance().execute(() -> {
            if (state != null) {
                state.receive(frame);
            }
        });
    }

    public static ClientContentReloadListener createReloadListener() {
        return new ClientContentReloadListener(() -> state == null ? ClientHooks.NONE : state.hooks());
    }
}
