package com.craisinlord.talkbox.client.input;

import com.craisinlord.talkbox.client.ClientInputSink;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

public final class TalkboxKeyMappings {
    public static final String CATEGORY = "key.categories.talkbox";

    private final KeyMapping advance = new KeyMapping("key.talkbox.advance", TalkboxKeys.ADVANCE_DEFAULT, CATEGORY);
    private final KeyMapping journal = new KeyMapping("key.talkbox.journal", TalkboxKeys.JOURNAL_DEFAULT, CATEGORY);
    private final KeyMapping backlog = new KeyMapping("key.talkbox.backlog", TalkboxKeys.BACKLOG_DEFAULT, CATEGORY);
    private final KeyMapping skip = new KeyMapping("key.talkbox.skip", TalkboxKeys.SKIP_DEFAULT, CATEGORY);
    private final KeyMapping settings = new KeyMapping("key.talkbox.settings", TalkboxKeys.SETTINGS_DEFAULT, CATEGORY);
    private final KeyMapping edit = new KeyMapping("key.talkbox.edit", TalkboxKeys.SETTINGS_DEFAULT, CATEGORY);
    private boolean advanceHeld;

    public List<KeyMapping> all() {
        return List.of(advance, journal, backlog, skip, settings, edit);
    }

    public KeyMapping advance() {
        return advance;
    }

    public KeyMapping journal() {
        return journal;
    }

    public KeyMapping settings() {
        return settings;
    }

    public KeyMapping backlog() {
        return backlog;
    }

    public KeyMapping edit() {
        return edit;
    }

    public KeyMapping skip() {
        return skip;
    }

    public boolean skipHeld() {
        return !skip.isUnbound() && !(Minecraft.getInstance().screen instanceof ChatScreen)
                && TalkboxKeys.isPhysicallyDown(InputConstants.getKey(skip.saveString()));
    }

    public Component skipKeyName() {
        return skip.getTranslatedKeyMessage();
    }

    public void poll(ClientInputSink sink) {
        while (advance.consumeClick()) {
            sink.onAdvance();
        }
        boolean held = advance.isDown();
        if (held != advanceHeld) {
            advanceHeld = held;
            sink.onAdvanceHeld(held);
        }
        while (journal.consumeClick()) {
            sink.onJournal();
        }
        while (backlog.consumeClick()) {
            sink.onBacklog();
        }
        while (skip.consumeClick()) {
            sink.onSkipPressed();
        }
        while (settings.consumeClick()) {
            sink.onSettings();
        }
        while (edit.consumeClick()) {
            sink.onEdit();
        }
    }
}
