package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.TalkboxClient;
import java.net.URI;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

public final class EditorLinkScreen extends ConfirmLinkScreen implements EditorPanel {
    private final Screen parent;
    private boolean answered;

    private EditorLinkScreen(Screen parent, URI address) {
        super(open -> answer(open, address), QuickFixText.LINK, address.toString(), true);
        this.parent = parent;
    }

    public static void ask(URI address) {
        Screen parent = Minecraft.getInstance().screen;
        if (parent instanceof QuickFixScreen panel) {
            panel.keepOpen();
        }
        Minecraft.getInstance().setScreen(new EditorLinkScreen(parent, address));
    }

    private static void answer(boolean open, URI address) {
        if (open) {
            Util.getPlatform().openUri(address);
        }
        if (Minecraft.getInstance().screen instanceof EditorLinkScreen asked) {
            asked.answered = true;
            Minecraft.getInstance().setScreen(asked.parent);
            if (asked.parent == null || asked.parent instanceof ConversationScreen) {
                TalkboxClient.state().ui().resume();
            }
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (!answered && parent instanceof QuickFixScreen panel) {
            panel.abandon();
        }
    }
}
