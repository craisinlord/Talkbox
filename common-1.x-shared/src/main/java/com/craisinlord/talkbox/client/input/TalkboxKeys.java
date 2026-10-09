package com.craisinlord.talkbox.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class TalkboxKeys {
    public static final int ADVANCE_DEFAULT = InputConstants.KEY_RETURN;
    public static final int JOURNAL_DEFAULT = InputConstants.KEY_J;
    public static final int BACKLOG_DEFAULT = InputConstants.KEY_H;
    public static final int SKIP_DEFAULT = InputConstants.KEY_BACKSPACE;
    public static final int SETTINGS_DEFAULT = InputConstants.UNKNOWN.getValue();
    public static final int MOUSE_PRIMARY = InputConstants.MOUSE_BUTTON_LEFT;
    public static final int DEBUG_SCROLL_UP = InputConstants.KEY_PAGEUP;
    public static final int DEBUG_SCROLL_DOWN = InputConstants.KEY_PAGEDOWN;
    public static final int NO_CHOICE = -1;

    private static final int[] NUMBER_KEYS = {
            InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3,
            InputConstants.KEY_4, InputConstants.KEY_5, InputConstants.KEY_6,
            InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9
    };

    private TalkboxKeys() {}

    public static boolean isEscape(int key) {
        return key == InputConstants.KEY_ESCAPE;
    }

    public static boolean isConfirm(int key) {
        return key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
    }

    public static boolean isScreenAdvance(int key) {
        return isConfirm(key) || key == InputConstants.KEY_SPACE;
    }

    public static boolean isUp(int key) {
        return key == InputConstants.KEY_UP || key == InputConstants.KEY_W;
    }

    public static boolean isDown(int key) {
        return key == InputConstants.KEY_DOWN || key == InputConstants.KEY_S;
    }

    public static boolean isLeft(int key) {
        return key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A;
    }

    public static boolean isRight(int key) {
        return key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D;
    }

    public static boolean isMax(int key) {
        return key == InputConstants.KEY_M || key == InputConstants.KEY_END;
    }

    public static boolean isMin(int key) {
        return key == InputConstants.KEY_HOME;
    }

    public static boolean hasShift(int modifiers) {
        return (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
    }

    public static boolean isPhysicallyDown(InputConstants.Key key) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return key.getType() == InputConstants.Type.KEYSYM && key.getValue() != InputConstants.UNKNOWN.getValue()
                && InputConstants.isKeyDown(window, key.getValue());
    }

    public static boolean isPhysicallyDown(int keyCode) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), keyCode);
    }

    public static boolean isTab(int key) {
        return key == InputConstants.KEY_TAB;
    }

    public static boolean isReset(int key) {
        return key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE;
    }

    public static boolean isPageUp(int key) {
        return key == InputConstants.KEY_PAGEUP;
    }

    public static boolean isPageDown(int key) {
        return key == InputConstants.KEY_PAGEDOWN;
    }

    public static int choiceIndex(int key) {
        for (int i = 0; i < NUMBER_KEYS.length; i++) {
            if (NUMBER_KEYS[i] == key) {
                return i;
            }
        }
        return NO_CHOICE;
    }
}
