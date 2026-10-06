package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.quest.def.WaypointSpec;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

record AddonWaypoint(TbId id, String label, WaypointSpec spec) {
    AddonWaypoint {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(spec, "spec");
    }

    static AddonWaypoint at(TbId id, String label, TbId dimension, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Waypoint coordinates must be finite");
        }
        return new AddonWaypoint(id, label, WaypointSpec.at(new Vec3(x, y, z), dimension));
    }

    static AddonWaypoint npc(TbId id, String label, TbId npc) {
        return new AddonWaypoint(id, label, WaypointSpec.npc(Objects.requireNonNull(npc, "npc")));
    }
}
