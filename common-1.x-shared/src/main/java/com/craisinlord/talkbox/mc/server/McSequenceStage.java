package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.facing.FacingBody;
import com.craisinlord.talkbox.core.facing.FacingMode;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.ScenePose;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Path;

public final class McSequenceStage implements MotionStage {
    public static final double BLOCK_CENTER = 0.5;
    public static final double LOOSE_ARRIVAL_DISTANCE = 1.5;
    public static final int PATH_ACCURACY = 0;
    public static final float LOOK_TURN_SPEED = 360f;

    private final McServerPlatform platform;
    private final PlayerLocks locks;

    public McSequenceStage(McServerPlatform platform) {
        this.platform = platform;
        this.locks = new PlayerLocks(platform);
    }

    public void tick() {
        locks.tick();
        PlayerShields.tick(platform);
        AbilityStage.sweep(platform.server());
    }

    public void forget(UUID player) {
        locks.release(player);
        PlayerShields.forget(player);
    }

    public void clear() {
        locks.clear();
        PlayerShields.clear();
    }

    @Override
    public Vec3 playerPosition(UUID player) {
        ServerPlayer online = platform.player(player);
        return online == null ? Vec3.ZERO : new Vec3(online.getX(), online.getY(), online.getZ());
    }

    @Override
    public Optional<Vec3> npcPosition(NpcHandle npc) {
        if (npc == null) {
            return Optional.empty();
        }
        if (npc.kind() == NpcHandle.Kind.BLOCK) {
            return BlockHandles.parse(npc.handle()).map(location -> new Vec3(location.pos().getX() + BLOCK_CENTER,
                    location.pos().getY(), location.pos().getZ() + BLOCK_CENTER));
        }
        return platform.findEntity(npc).map(entity -> new Vec3(entity.getX(), entity.getY(), entity.getZ()));
    }

    @Override
    public void moveNpc(NpcHandle npc, Vec3 target, double speed) {
        Entity entity = platform.findEntity(npc).orElse(null);
        if (entity == null) {
            return;
        }
        if (entity instanceof TalkboxNpcEntity talkbox) {
            talkbox.setScriptedMove(true);
        }
        if (entity instanceof Mob mob) {
            platform.mobControl().hold(mob, false);
            Path path = mob.getNavigation().createPath(target.x(), target.y(), target.z(), PATH_ACCURACY);
            if (path != null && mob.getNavigation().moveTo(path, speed)) {
                follow(mob, target, speed);
                return;
            }
        }
        teleportNpc(npc, target);
    }

    @Override
    public boolean tryMoveNpc(NpcHandle npc, Vec3 target, double speed) {
        Entity entity = platform.findEntity(npc).orElse(null);
        if (!(entity instanceof Mob mob)) {
            return false;
        }
        if (entity instanceof TalkboxNpcEntity talkbox && talkbox.isTalking()) {
            talkbox.setScriptedMove(true);
        }
        Path path = mob.getNavigation().createPath(target.x(), target.y(), target.z(), PATH_ACCURACY);
        if (path == null) {
            return false;
        }
        mob.getNavigation().moveTo(path, speed);
        follow(mob, target, speed);
        return true;
    }

    private void follow(Mob mob, Vec3 target, double speed) {
        if (!(mob instanceof TalkboxNpcEntity)) {
            platform.mobControl().moveTo(mob, target, speed);
        }
    }

    @Override
    public void setWanderArea(NpcHandle npc, Vec3 center, int radius, double speed) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof PathfinderMob mob) {
                if (radius > 0) {
                    mob.restrictTo(BlockPos.containing(center.x(), center.y(), center.z()), radius);
                } else {
                    mob.clearRestriction();
                }
            }
            if (entity instanceof TalkboxNpcEntity talkbox) {
                talkbox.setWander(radius, speed);
            }
        });
    }

    @Override
    public void setBehaviorPose(NpcHandle npc, String poseOrNull) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof TalkboxNpcEntity talkbox) {
                talkbox.setBehaviorPose(poseOrNull);
            }
        });
    }

    @Override
    public void holdNpc(NpcHandle npc, boolean held) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof Mob mob) {
                platform.mobControl().hold(mob, held);
            }
        });
    }

    @Override
    public Optional<FacingBody> facingBody(NpcHandle npc, UUID player, String lookPose) {
        ServerPlayer online = platform.player(player);
        Entity entity = platform.findEntity(npc).orElse(null);
        if (online == null || !(entity instanceof Mob mob) || mob.level() != online.level()) {
            return Optional.empty();
        }
        return Optional.of(new FacingBody(facingMode(mob, lookPose), eyes(mob), eyes(online),
                new Facing(mob.yBodyRot, mob.yHeadRot, mob.getXRot()), mob.getMaxHeadYRot(), mob.getMaxHeadXRot()));
    }

    private FacingMode facingMode(Mob mob, String lookPose) {
        if (mob.isNoAi() || mob.isSleeping()) {
            return FacingMode.NONE;
        }
        FacingMode mode = mob instanceof TalkboxNpcEntity talkbox ? talkbox.facingMode(lookPose) : FacingMode.FULL;
        boolean fixed = mob.isPassenger() || mob.hasPose(Pose.SITTING) || mob instanceof TamableAnimal pet && pet.isInSittingPose()
                || platform.mobControl().movesWhileTalking(mob.getUUID());
        return mode == FacingMode.FULL && fixed ? FacingMode.HEAD : mode;
    }

    private static Vec3 eyes(LivingEntity entity) {
        return new Vec3(entity.getX(), entity.getEyeY(), entity.getZ());
    }

    @Override
    public void faceNpc(NpcHandle npc, Facing facing) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof LivingEntity living) {
                living.setYRot(facing.bodyYaw());
                living.setXRot(facing.pitch());
                living.setYHeadRot(facing.headYaw());
                living.setYBodyRot(facing.bodyYaw());
            }
        });
    }

    @Override
    public Optional<TbId> npcDimension(NpcHandle npc) {
        return platform.findEntity(npc).map(entity -> McIds.fromLocation(entity.level().dimension().location()));
    }

    @Override
    public Optional<TbId> playerDimension(UUID player) {
        ServerPlayer online = platform.player(player);
        return online == null ? Optional.empty() : Optional.of(McIds.fromLocation(online.level().dimension().location()));
    }

    @Override
    public NpcBody bodyKind(NpcHandle npc) {
        Entity entity = platform.findEntity(npc).orElse(null);
        if (entity instanceof TalkboxNpcEntity) {
            return NpcBody.TALKBOX_NPC;
        }
        return entity instanceof Mob ? NpcBody.MOB : NpcBody.OTHER;
    }

    @Override
    public void teleportNpc(NpcHandle npc, Vec3 target) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof Mob mob) {
                mob.getNavigation().stop();
            }
            if (entity instanceof TalkboxNpcEntity talkbox) {
                talkbox.setScriptedMove(false);
            }
            platform.mobControl().release(entity);
            if (!AbilityStage.teleport(entity, target.x(), target.y(), target.z())) {
                entity.teleportTo(target.x(), target.y(), target.z());
            }
        });
    }

    @Override
    public void stopNpc(NpcHandle npc) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof Mob mob) {
                mob.getNavigation().stop();
            }
            if (entity instanceof TalkboxNpcEntity talkbox) {
                talkbox.setScriptedMove(false);
            }
            platform.mobControl().release(entity);
        });
    }

    @Override
    public boolean hasArrived(NpcHandle npc, Vec3 target) {
        Optional<Entity> found = platform.findEntity(npc);
        if (found.isEmpty()) {
            return MotionStage.super.hasArrived(npc, target);
        }
        Entity entity = found.get();
        Optional<Boolean> flight = AbilityStage.arrived(entity, mc(target));
        if (flight.isPresent()) {
            return flight.get();
        }
        double distance = new Vec3(entity.getX(), entity.getY(), entity.getZ()).distanceTo(target);
        boolean idle = !(entity instanceof Mob mob) || mob.getNavigation().isDone();
        boolean arrived = distance <= ARRIVAL_DISTANCE || (idle && distance <= LOOSE_ARRIVAL_DISTANCE);
        if (arrived && entity instanceof TalkboxNpcEntity talkbox) {
            talkbox.setScriptedMove(false);
        }
        return arrived;
    }

    @Override
    public void lookNpc(NpcHandle npc, Vec3 point) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof TalkboxNpcEntity talkbox) {
                talkbox.setScriptedLook(point.x(), point.y(), point.z());
            }
            if (entity instanceof Mob mob) {
                mob.getLookControl().setLookAt(point.x(), point.y(), point.z(), LOOK_TURN_SPEED, LOOK_TURN_SPEED);
            }
            if (entity instanceof LivingEntity living) {
                float yaw = (float) Math.toDegrees(Math.atan2(-(point.x() - entity.getX()), point.z() - entity.getZ()));
                living.setYHeadRot(yaw);
                living.setYBodyRot(yaw);
            }
        });
    }

    @Override
    public Optional<String> npcPose(NpcHandle npc) {
        return platform.findEntity(npc).filter(TalkboxNpcEntity.class::isInstance).map(entity -> ((TalkboxNpcEntity) entity).behaviorPose());
    }

    @Override
    public void poseNpc(NpcHandle npc, String pose) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (!(entity instanceof TalkboxNpcEntity talkbox)) {
                return;
            }
            talkbox.setBehaviorPose(pose == null || pose.isEmpty() ? null : pose);
            if (ScenePose.holdsStill(pose)) {
                talkbox.getNavigation().stop();
                talkbox.setScriptedMove(false);
            } else if (ScenePose.STAND.equals(pose) && talkbox.isPassenger() && !(talkbox.getVehicle() instanceof LivingEntity)) {
                talkbox.stopRiding();
            }
        });
    }

    @Override
    public boolean mountNpc(NpcHandle npc, MountSpec mount) {
        return platform.findEntity(npc).map(entity -> AbilityStage.mount(entity, mount)).orElse(false);
    }

    @Override
    public boolean dismountNpc(NpcHandle npc, boolean removeMount) {
        return platform.findEntity(npc).map(entity -> AbilityStage.dismount(entity, removeMount)).orElse(false);
    }

    @Override
    public boolean flyNpc(NpcHandle npc, Vec3 target, double speed, boolean land) {
        boolean flying = platform.findEntity(npc).map(entity -> AbilityStage.fly(entity, mc(target), speed, land)).orElse(false);
        if (!flying) {
            platform.log().warn("Talkbox sequence: npc_fly needs a mounted Talkbox NPC");
        }
        return flying;
    }

    @Override
    public boolean circleNpc(NpcHandle npc, Vec3 center, double radius, double height, int ticks, double speed) {
        boolean circling = platform.findEntity(npc).map(entity -> AbilityStage.circle(entity, mc(center), radius, height, ticks, speed)).orElse(false);
        if (!circling) {
            platform.log().warn("Talkbox sequence: npc_circle needs a mounted Talkbox NPC");
        }
        return circling;
    }

    @Override
    public boolean castSpell(NpcHandle npc, SpellCast cast, Vec3 at, Optional<NpcHandle> targetNpc, UUID targetPlayer, boolean cosmetic) {
        Entity caster = platform.findEntity(npc).orElse(null);
        if (caster == null) {
            return false;
        }
        Entity victim = targetNpc.flatMap(platform::findEntity).orElse(targetPlayer == null ? null : platform.player(targetPlayer));
        if (caster instanceof Mob mob && victim != null) {
            mob.getLookControl().setLookAt(victim, LOOK_TURN_SPEED, LOOK_TURN_SPEED);
        }
        boolean done = AbilityStage.cast(caster, cast, victim, mc(at), cosmetic);
        if (!done) {
            platform.log().warn("Talkbox sequence: " + cast.describe() + " was not cast; is its mod installed?");
        }
        return done;
    }

    @Override
    public boolean boardNpc(NpcHandle npc, Vec3 near, double radius) {
        boolean seated = platform.findEntity(npc).map(entity -> AbilityStage.board(entity, mc(near), radius)).orElse(false);
        if (!seated) {
            platform.log().warn("Talkbox sequence: npc_board found no free seat within " + radius + " blocks");
        }
        return seated;
    }

    @Override
    public boolean assembleShip(UUID player, String piece, String ship) {
        ServerPlayer online = platform.player(player);
        if (online == null) {
            return false;
        }
        AbilityHooks.Assembly result = AbilityStage.assembleShip(online.serverLevel(), online.blockPosition(), piece, ship);
        if (!result.done()) {
            platform.log().warn("Talkbox sequence: ship_assemble: " + result.message());
        }
        return result.done();
    }

    @Override
    public boolean npcPiloting(NpcHandle npc) {
        return platform.findEntity(npc).map(AbilityStage::piloting).orElse(false);
    }

    @Override
    public boolean pilotNpc(NpcHandle npc, Vec3 target, PilotOrder order, boolean instant) {
        boolean flying = platform.findEntity(npc).map(entity -> AbilityStage.pilot(entity, mc(target), order, instant)).orElse(false);
        if (!flying) {
            platform.log().warn("Talkbox sequence: npc_pilot needs Create Aeronautics and an NPC on a ship"
                    + (order.ship() == null ? "" : " or a ship named " + order.ship()));
        }
        return flying;
    }

    private static net.minecraft.world.phys.Vec3 mc(Vec3 pos) {
        return new net.minecraft.world.phys.Vec3(pos.x(), pos.y(), pos.z());
    }

    @Override
    public void gesture(NpcHandle npc, String gesture) {
        gesture(npc, gesture, GestureCatalog.DEFAULT_TICKS);
    }

    @Override
    public void gesture(NpcHandle npc, String gesture, int ticks) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (entity instanceof TalkboxNpcEntity) {
                platform.runtime().npcGesture(npc, gesture, ticks);
            } else if (entity instanceof LivingEntity living && !GestureCatalog.isClear(gesture)) {
                living.swing(InteractionHand.MAIN_HAND, true);
            }
        });
    }

    @Override
    public void emote(NpcHandle npc, String emote, int ticks) {
        platform.runtime().npcEmote(npc, emote, ticks);
    }

    @Override
    public void particles(UUID viewer, TbId particle, Vec3 at, int count, Vec3 spread, double speed) {
        ServerPlayer player = platform.player(viewer);
        if (player == null) {
            return;
        }
        Optional<ParticleType<?>> type = BuiltInRegistries.PARTICLE_TYPE.getOptional(McIds.toLocation(particle));
        if (type.isEmpty() || !(type.get() instanceof ParticleOptions options)) {
            platform.log().warn("Talkbox sequence particle " + particle + " is unknown or needs parameters");
            return;
        }
        player.serverLevel().sendParticles(player, options, true, at.x(), at.y(), at.z(), Math.max(1, count),
                spread.x(), spread.y(), spread.z(), speed);
    }

    @Override
    public void sound(UUID player, TbId sound, Vec3 at, float volume, float pitch) {
        ServerPlayer online = platform.player(player);
        if (online != null) {
            online.connection.send(new ClientboundSoundPacket(SoundPackets.holder(sound), SoundSource.NEUTRAL,
                    at.x(), at.y(), at.z(), volume, pitch, online.getRandom().nextLong()));
        }
    }

    @Override
    public void lockPlayer(UUID player, boolean locked) {
        if (locked) {
            locks.lock(player);
        } else {
            locks.release(player);
        }
    }

    @Override
    public void protectPlayer(UUID player, boolean on) {
        ServerPlayer online = platform.player(player);
        if (!on) {
            PlayerShields.lower(platform.server(), player);
        } else if (online != null) {
            PlayerShields.raise(online);
        }
    }

    @Override
    public Optional<StructureFrame> structureAt(UUID player, String selector) {
        ServerPlayer online = platform.player(player);
        return online == null ? Optional.empty() : McStructures.frameAt(online, selector);
    }

    @Override
    public Optional<StructureFrame> pieceAt(UUID player, String selector) {
        ServerPlayer online = platform.player(player);
        if (online == null) {
            return Optional.empty();
        }
        Optional<StructureFrame> built = selector == null || selector.endsWith("*") ? Optional.empty()
                : RunningServer.get().flatMap(running -> running.builds().frame(player, TbId.parse(selector, "minecraft")));
        return built.isPresent() ? built : McPieces.frameAt(online, selector);
    }
}
