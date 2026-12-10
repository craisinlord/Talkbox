package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.List;

public record BattleArea(TbId dimension, List<Vec3> centers, double radius, List<String> known) {
    public static final double DEFAULT_RADIUS = 64;
    public static final double MIN_RADIUS = 8;
    public static final double MAX_RADIUS = 256;

    public BattleArea {
        centers = centers == null ? List.of() : List.copyOf(centers);
        known = known == null ? List.of() : List.copyOf(known);
        radius = radius > 0 ? Math.min(MAX_RADIUS, radius) : DEFAULT_RADIUS;
    }

    public static BattleArea around(TbId dimension, Vec3 center, double radius) {
        return new BattleArea(dimension, center == null ? List.of() : List.of(center), radius, List.of());
    }
}
