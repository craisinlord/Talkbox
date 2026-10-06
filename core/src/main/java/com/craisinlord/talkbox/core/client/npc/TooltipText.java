package com.craisinlord.talkbox.core.client.npc;

public final class TooltipText {
    private TooltipText() {}

    public static String choose(boolean perPlayerKnown, String perPlayerJson, String plateJson) {
        String chosen = perPlayerKnown ? perPlayerJson : plateJson;
        return chosen == null ? "" : chosen;
    }
}
