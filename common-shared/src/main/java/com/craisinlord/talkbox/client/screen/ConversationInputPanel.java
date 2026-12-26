package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.style.ThemeDefinition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

public final class ConversationInputPanel {
    public static final int FIELD_HEIGHT = 18;
    public static final int DEFAULT_MAX_LENGTH = 64;
    private static final Component HINT = Component.translatableWithFallback("talkbox.screen.input.hint",
            "Type your answer and press Enter");

    private final ConversationIntents intents;
    private EditBox field;
    private boolean active;
    private boolean refocus;
    private int allowed = DEFAULT_MAX_LENGTH;

    public ConversationInputPanel(ConversationIntents intents) {
        this.intents = intents;
    }

    public void attach(Consumer<EditBox> adder, Font font, int screenWidth) {
        String previous = field == null ? "" : field.getValue();
        field = new EditBox(font, 0, 0, Math.max(1, screenWidth / 2), FIELD_HEIGHT, HINT);
        field.setHint(HINT);
        field.setMaxLength(allowed);
        field.setValue(previous);
        field.setVisible(active);
        field.active = active;
        adder.accept(field);
        refocus = active;
    }

    public void sync(boolean shouldBeActive, int maxLength, Screen screen) {
        if (field == null) {
            return;
        }
        if (shouldBeActive != active) {
            active = shouldBeActive;
            field.setVisible(active);
            field.active = active;
            field.setValue("");
            if (active) {
                screen.setFocused(field);
            }
        } else if (refocus) {
            screen.setFocused(field);
        }
        refocus = false;
        allowed = maxLength > 0 ? maxLength : DEFAULT_MAX_LENGTH;
        field.setMaxLength(allowed);
    }

    public void position(ConversationLayout layout, ThemeDefinition theme) {
        if (field == null) {
            return;
        }
        field.setWidth(layout.textWidth());
        field.setX(layout.textX());
        field.setY(layout.boxBottom() - theme.padding().bottom() - FIELD_HEIGHT);
    }

    public void submit() {
        if (field != null && active) {
            intents.submitInput(field.getValue());
        }
    }
}
