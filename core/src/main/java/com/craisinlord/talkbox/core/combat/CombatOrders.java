package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

public record CombatOrders(CombatSpec spec, UUID leader, boolean followLeader, double followDistance, TbId battle, EntityFilter enemies,
        EntityFilter boss) {
    public static final double DEFAULT_FOLLOW_DISTANCE = 4;

    public CombatOrders {
        Objects.requireNonNull(spec, "spec");
        enemies = enemies == null ? EntityFilter.NONE : enemies;
        boss = boss == null ? EntityFilter.NONE : boss;
        followDistance = followDistance > 0 ? followDistance : DEFAULT_FOLLOW_DISTANCE;
    }

    public static CombatOrders standing(CombatSpec spec) {
        return new CombatOrders(spec, null, false, DEFAULT_FOLLOW_DISTANCE, null, null, null);
    }

    public static CombatOrders ally(CombatSpec spec, UUID leader, double distance) {
        return new CombatOrders(spec, leader, false, distance, null, null, null);
    }

    public CombatOrders inBattle(TbId battleId, EntityFilter battleEnemies, EntityFilter battleBoss) {
        return new CombatOrders(spec, leader, followLeader, followDistance, battleId, enemies.plus(battleEnemies), boss.plus(battleBoss));
    }

    public CombatOrders following() {
        return new CombatOrders(spec, leader, true, followDistance, battle, enemies, boss);
    }

    public CombatSide side() {
        return spec.side();
    }

    public boolean avoids(TbId type, Predicate<TbId> hasTag) {
        return spec.avoid().matches(type, hasTag) && !enemies.matches(type, hasTag);
    }
}
