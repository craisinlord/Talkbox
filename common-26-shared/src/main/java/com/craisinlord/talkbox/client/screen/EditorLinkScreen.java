package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McScreens;
import java.net.URI;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

public final class EditorLinkScreen extends ConfirmLinkScreen implements EditorPanel {
    private final Screen parent;
    private boolean answered;

    private EditorLinkScreen(Screen parent, URI address) {
        super(open -> answer(open, address), QuickFixText.LINK, address, true);
        this.parent = parent;
    }

    public static void ask(URI address) {
        Screen parent = McScreens.current();
        if (parent instanceof QuickFixScreen panel) {
            panel.keepOpen();
        }
        McScreens.open(new EditorLinkScreen(parent, address));
    }

    private static void answer(boolean open, URI address) {
        if (open) {
            McScreens.openLink(address);
        }
        if (McScreens.current() instanceof EditorLinkScreen asked) {
            asked.answered = true;
            McScreens.open(asked.parent);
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
