package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.client.editor.QuickFixTool;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.mixin.client.MultiLineEditBoxAccessor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;

final class QuickFixTags {
    private QuickFixTags() {}

    static void insert(MultiLineEditBox box, QuickFixTool tool) {
        MultilineTextField field = ((MultiLineEditBoxAccessor) box).talkbox$textField();
        String text = tool.around(field.getSelectedText());
        if (field.value().length() + text.length() > EditorSave.MAX_TEXT_CHARS) {
            return;
        }
        field.insertText(text);
        field.setSelecting(false);
        field.seekCursor(Whence.RELATIVE, -tool.caretBack());
    }
}
