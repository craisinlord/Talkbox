package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import java.util.Optional;
import java.util.UUID;

public interface SequenceStage {
    double ARRIVAL_DISTANCE = 0.75;

    Vec3 playerPosition(UUID player);

    Optional<Vec3> npcPosition(NpcHandle npc);

    void moveNpc(NpcHandle npc, Vec3 target, double speed);

    void teleportNpc(NpcHandle npc, Vec3 target);

    default void stopNpc(NpcHandle npc) {}

    default boolean hasArrived(NpcHandle npc, Vec3 target) {
        return npcPosition(npc).map(p -> p.distanceTo(target) <= ARRIVAL_DISTANCE).orElse(true);
    }

    void lookNpc(NpcHandle npc, Vec3 point);

    default Optional<String> npcPose(NpcHandle npc) {
        return Optional.empty();
    }

    default void poseNpc(NpcHandle npc, String pose) {}

    default boolean mountNpc(NpcHandle npc, MountSpec mount) {
        return false;
    }

    default boolean dismountNpc(NpcHandle npc, boolean removeMount) {
        return false;
    }

    default boolean flyNpc(NpcHandle npc, Vec3 target, double speed, boolean land) {
        return false;
    }

    default boolean circleNpc(NpcHandle npc, Vec3 center, double radius, double height, int ticks, double speed) {
        return false;
    }

    default boolean castSpell(NpcHandle npc, SpellCast cast, Vec3 at, Optional<NpcHandle> targetNpc, UUID targetPlayer, boolean cosmetic) {
        return false;
    }

    default boolean boardNpc(NpcHandle npc, Vec3 near, double radius) {
        return false;
    }

    default boolean pilotNpc(NpcHandle npc, Vec3 target, PilotOrder order, boolean instant) {
        return false;
    }

    default boolean npcPiloting(NpcHandle npc) {
        return false;
    }

    default boolean assembleShip(UUID player, String piece, String ship) {
        return false;
    }

    void gesture(NpcHandle npc, String gesture);

    default void gesture(NpcHandle npc, String gesture, int ticks) {
        gesture(npc, gesture);
    }

    void emote(NpcHandle npc, String emote, int ticks);

    void particles(UUID viewer, TbId particle, Vec3 at, int count, Vec3 spread, double speed);

    void sound(UUID player, TbId sound, Vec3 at, float volume, float pitch);

    void lockPlayer(UUID player, boolean locked);

    default void protectPlayer(UUID player, boolean on) {}

    default Optional<StructureFrame> structureAt(UUID player, String selector) {
        return Optional.empty();
    }

    default Optional<StructureFrame> pieceAt(UUID player, String selector) {
        return Optional.empty();
    }
}
