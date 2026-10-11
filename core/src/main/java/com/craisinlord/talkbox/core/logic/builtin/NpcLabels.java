package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.TbId;

final class NpcLabels {
    private NpcLabels() {}

    static String of(TbId npc) {
        return npc == null ? "this NPC" : npc.toString();
    }

    static String dialogue(TbId dialogue) {
        return dialogue == null ? "" : dialogue + "#";
    }
}
