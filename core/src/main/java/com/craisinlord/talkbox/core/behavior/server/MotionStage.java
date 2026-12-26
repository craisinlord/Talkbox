package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.facing.FacingBody;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.server.SequenceStage;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public interface MotionStage extends SequenceStage {
    enum NpcBody { TALKBOX_NPC, MOB, OTHER }

    default boolean tryMoveNpc(NpcHandle npc, Vec3 target, double speed) {
        moveNpc(npc, target, speed);
        return true;
    }

    default void setWanderArea(NpcHandle npc, Vec3 center, int radius, double speed) {}

    default void setBehaviorPose(NpcHandle npc, String poseOrNull) {}

    default void holdNpc(NpcHandle npc, boolean held) {}

    default Optional<FacingBody> facingBody(NpcHandle npc, UUID player, String lookPose) {
        return Optional.empty();
    }

    default void faceNpc(NpcHandle npc, Facing facing) {}

    default Optional<TbId> npcDimension(NpcHandle npc) {
        return Optional.empty();
    }

    default Optional<TbId> playerDimension(UUID player) {
        return Optional.empty();
    }

    default NpcBody bodyKind(NpcHandle npc) {
        return NpcBody.OTHER;
    }

    static MotionStage wrap(SequenceStage stage) {
        Objects.requireNonNull(stage, "stage");
        if (stage instanceof MotionStage motion) {
            return motion;
        }
        return new MotionStage() {
            @Override
            public Vec3 playerPosition(UUID player) {
                return stage.playerPosition(player);
            }

            @Override
            public Optional<Vec3> npcPosition(NpcHandle npc) {
                return stage.npcPosition(npc);
            }

            @Override
            public void moveNpc(NpcHandle npc, Vec3 target, double speed) {
                stage.moveNpc(npc, target, speed);
            }

            @Override
            public void teleportNpc(NpcHandle npc, Vec3 target) {
                stage.teleportNpc(npc, target);
            }

            @Override
            public void stopNpc(NpcHandle npc) {
                stage.stopNpc(npc);
            }

            @Override
            public boolean hasArrived(NpcHandle npc, Vec3 target) {
                return stage.hasArrived(npc, target);
            }

            @Override
            public void lookNpc(NpcHandle npc, Vec3 point) {
                stage.lookNpc(npc, point);
            }

            @Override
            public void gesture(NpcHandle npc, String gesture) {
                stage.gesture(npc, gesture);
            }

            @Override
            public void gesture(NpcHandle npc, String gesture, int ticks) {
                stage.gesture(npc, gesture, ticks);
            }

            @Override
            public void emote(NpcHandle npc, String emote, int ticks) {
                stage.emote(npc, emote, ticks);
            }

            @Override
            public void particles(UUID viewer, TbId particle, Vec3 at, int count, Vec3 spread, double speed) {
                stage.particles(viewer, particle, at, count, spread, speed);
            }

            @Override
            public void sound(UUID player, TbId sound, Vec3 at, float volume, float pitch) {
                stage.sound(player, sound, at, volume, pitch);
            }

            @Override
            public void lockPlayer(UUID player, boolean locked) {
                stage.lockPlayer(player, locked);
            }

            @Override
            public void protectPlayer(UUID player, boolean on) {
                stage.protectPlayer(player, on);
            }
        };
    }
}
