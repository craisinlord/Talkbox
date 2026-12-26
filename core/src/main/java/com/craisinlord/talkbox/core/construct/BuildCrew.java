package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;

public record BuildCrew(int count, List<TbId> npcs, int radius) {
    public static final BuildCrew NONE = new BuildCrew(0, List.of(), 0);
    public static final int DEFAULT_RADIUS = 48;
    public static final int MAX_RADIUS = 96;
    public static final int MAX_WORKERS = 8;

    public BuildCrew {
        npcs = List.copyOf(npcs);
    }
}
