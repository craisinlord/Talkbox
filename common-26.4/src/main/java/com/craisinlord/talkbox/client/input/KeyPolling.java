package com.craisinlord.talkbox.client.input;

import com.mojang.blaze3d.platform.InputConstants;

public final class KeyPolling {
    private KeyPolling() {}

    public static boolean isKeyboard(InputConstants.Key key) {
        return key.getType() == InputConstants.Type.KEYBOARD && !key.equals(InputConstants.UNKNOWN);
    }

    public static boolean isDown(int key) {
        return InputConstants.isKeyDown(key);
    }
}
