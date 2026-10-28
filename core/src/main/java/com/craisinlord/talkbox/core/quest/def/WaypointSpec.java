package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.sequence.Vec3;

public record WaypointSpec(Vec3 pos, TbId dimension, TbId npc, TextSource label) {
    public WaypointSpec {
        if (pos == null && npc == null) {
            throw new IllegalArgumentException("a waypoint needs a position or an NPC");
        }
        label = label == null ? TextSource.EMPTY : label;
    }

    public static WaypointSpec at(Vec3 pos, TbId dimension) {
        return new WaypointSpec(pos, dimension, null, null);
    }

    public static WaypointSpec npc(TbId npc) {
        return new WaypointSpec(null, null, npc, null);
    }

    public boolean followsNpc() {
        return npc != null;
    }
}
