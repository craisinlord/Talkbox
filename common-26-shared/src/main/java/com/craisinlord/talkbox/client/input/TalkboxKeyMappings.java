package com.craisinlord.talkbox.client.input;

import com.craisinlord.talkbox.client.ClientInputSink;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.mc.McIds;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class TalkboxKeyMappings {
    public static final Identifier CATEGORY_ID = McIds.talkbox("talkbox");

    private final KeyMapping.Category category = new KeyMapping.Category(CATEGORY_ID);

    private final KeyMapping advance = new KeyMapping("key.talkbox.advance", TalkboxKeys.ADVANCE_DEFAULT, category);
    private final KeyMapping journal = new KeyMapping("key.talkbox.journal", TalkboxKeys.JOURNAL_DEFAULT, category);
    private final KeyMapping backlog = new KeyMapping("key.talkbox.backlog", TalkboxKeys.BACKLOG_DEFAULT, category);
    private final KeyMapping skip = new KeyMapping("key.talkbox.skip", TalkboxKeys.SKIP_DEFAULT, category);
    private final KeyMapping settings = new KeyMapping("key.talkbox.settings", TalkboxKeys.SETTINGS_DEFAULT, category);
    private final KeyMapping edit = new KeyMapping("key.talkbox.edit", TalkboxKeys.SETTINGS_DEFAULT, category);
    private boolean advanceHeld;

    public KeyMapping.Category category() {
        return category;
    }

    public List<KeyMapping> all() {
        return List.of(advance, journal, backlog, skip, settings, edit);
    }

    public KeyMapping edit() {
        return edit;
    }

    public KeyMapping skip() {
        return skip;
    }

    public boolean skipHeld() {
        if (skip.isUnbound() || McScreens.current() instanceof ChatScreen) {
            return false;
        }
        InputConstants.Key key = InputConstants.getKey(skip.saveString());
        if (key.getType() == InputConstants.Type.MOUSE) {
            return MouseButtons.isDown(key.getValue());
        }
        return KeyPolling.isKeyboard(key) ? TalkboxKeys.isPhysicallyDown(key) : skip.isDown();
    }

    public Component skipKeyName() {
        return skip.getTranslatedKeyMessage();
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
