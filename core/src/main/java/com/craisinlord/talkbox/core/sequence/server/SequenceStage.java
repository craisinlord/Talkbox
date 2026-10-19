package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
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

    void gesture(NpcHandle npc, String gesture);

    default void gesture(NpcHandle npc, String gesture, int ticks) {
        gesture(npc, gesture);
    }

    void emote(NpcHandle npc, String emote, int ticks);

    void particles(UUID viewer, TbId particle, Vec3 at, int count, Vec3 spread, double speed);

    void sound(UUID player, TbId sound, Vec3 at, float volume, float pitch);

    void lockPlayer(UUID player, boolean locked);
}
