package com.craisinlord.talkbox.client.input;

import java.util.BitSet;

public final class MouseButtons {
    private static final BitSet DOWN = new BitSet();

    private MouseButtons() {}

    public static void set(int button, boolean down) {
        if (button >= 0) {
            DOWN.set(button, down);
        }
    }

    public static boolean isDown(int button) {
        return button >= 0 && DOWN.get(button);
    }
}
