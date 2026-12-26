package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface CombatStage {
    CombatStage NONE = new CombatStage() {};

    record Spawn(TbId dimension, Vec3 pos, String tag, String arrival, boolean enemy, CombatOrders orders, UUID aggroAt) {}

    default boolean supported() {
        return false;
    }

    default void engage(NpcHandle npc, CombatOrders orders) {}

    default void disengage(NpcHandle npc) {}

    default boolean isEngaged(NpcHandle npc) {
        return false;
    }

    default boolean isFighting(NpcHandle npc) {
        return false;
    }

    default AllyState state(String entity) {
        return AllyState.MISSING;
    }

    default boolean revive(String entity) {
        return false;
    }

    default boolean travel(NpcHandle npc, TbId dimension, Vec3 pos) {
        return false;
    }

    default Optional<String> spawnNpc(TbId npc, Spawn spawn) {
        return Optional.empty();
    }

    default Optional<String> spawnActor(TbId npc, TbId dimension, Vec3 pos, float yaw, boolean seat) {
        return Optional.empty();
    }

    default Optional<String> spawnEntity(TbId type, Spawn spawn) {
        return Optional.empty();
    }

    default void remove(String entity, String effect) {}

    default int removeTagged(String tag) {
        return 0;
    }

    default int removeTagged(Set<String> tags) {
        int removed = 0;
        for (String tag : tags) {
            removed += removeTagged(tag);
        }
        return removed;
    }

    default void setAway(NpcHandle npc, boolean away) {}

    default boolean isAway(NpcHandle npc) {
        return false;
    }

    default BossView boss(BattleArea area, EntityFilter boss) {
        return BossView.MISSING;
    }

    default boolean insideStructure(UUID player, String structure) {
        return false;
    }

    default boolean playerAlive(UUID player) {
        return true;
    }

    default void arrivalEffect(TbId dimension, Vec3 pos, String style) {}

    default Optional<Vec3> waystoneNear(TbId dimension, Vec3 pos, double radius) {
        return Optional.empty();
    }

    default boolean scaleBoss(BattleArea area, EntityFilter boss, double multiplier) {
        return false;
    }
}
