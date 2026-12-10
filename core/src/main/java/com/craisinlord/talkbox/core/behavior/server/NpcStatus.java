package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.Activity;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record NpcStatus(TbId npc, String entity, String activity, String block, UUID player) {
    public static final String WALK = "walk";
    public static final String FOLLOW = "follow";
    public static final String LEAD = "lead";
    public static final String HOME = "home";
    public static final String ALLY = "ally";
    public static final List<String> ACTIVITIES = List.of(WALK, FOLLOW, ALLY, LEAD, Activity.STAND, Activity.WANDER, Activity.PATROL,
            Activity.SIT, Activity.SLEEP, HOME);

    public NpcStatus {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(activity, "activity");
    }

    public boolean isActivity(String name, UUID viewer) {
        if (!activity.equals(name)) {
            return false;
        }
        if (FOLLOW.equals(name) || LEAD.equals(name) || ALLY.equals(name)) {
            return player != null && player.equals(viewer);
        }
        return true;
    }
}
