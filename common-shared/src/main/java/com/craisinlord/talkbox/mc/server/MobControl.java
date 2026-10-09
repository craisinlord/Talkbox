package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.mc.entity.NpcTalkTracker;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;

public final class MobControl {
    public static final double ARRIVED = 1.0;
    public static final double RETARGET = 0.5;
    public static final int CLOSE_ENOUGH = 1;

    public static final int RETRY_TICKS = 10;
    public static final int MAX_RETRY_TICKS = 100;
    public static final int GIVE_UP_TICKS = 600;
    public static final double PROGRESS_STEP = 0.5;

    private static final class Move {
        private final Vec3 target;
        private final double speed;
        private final boolean whileTalking;
        private double best = Double.MAX_VALUE;
        private int stuckTicks;
        private int attempts;
        private int retryIn;

        private Move(Vec3 target, double speed, boolean whileTalking) {
            this.target = target;
            this.speed = speed;
            this.whileTalking = whileTalking;
        }

        private boolean same(Vec3 otherTarget, double otherSpeed, boolean otherTalking) {
            return speed == otherSpeed && whileTalking == otherTalking && target.distanceTo(otherTarget) < RETARGET;
        }

        private boolean progress(double distance) {
            if (distance < best - PROGRESS_STEP) {
                best = distance;
                stuckTicks = 0;
                attempts = 0;
                retryIn = 0;
            }
            return ++stuckTicks < GIVE_UP_TICKS;
        }

        private boolean retries() {
            if (retryIn > 0) {
                retryIn--;
                return false;
            }
            attempts++;
            retryIn = Math.min(MAX_RETRY_TICKS, RETRY_TICKS * attempts);
            return true;
        }
    }

    private final NpcTalkTracker talk;
    private final Map<UUID, Move> moves = new HashMap<>();
    private final Set<UUID> held = new HashSet<>();

    public MobControl(NpcTalkTracker talk) {
        this.talk = talk;
        talk.setScripted(this::movesWhileTalking);
    }

    public void moveTo(Mob mob, Vec3 target, double speed) {
        held.remove(mob.getUUID());
        boolean talking = talk.isTalking(mob);
        Move current = moves.get(mob.getUUID());
        if (current == null || !current.same(target, speed, talking)) {
            current = new Move(target, speed, talking);
            moves.put(mob.getUUID(), current);
        }
        steer(mob, current);
    }

    public void hold(Mob mob, boolean value) {
        if (value) {
            moves.remove(mob.getUUID());
            held.add(mob.getUUID());
            mob.getNavigation().stop();
        } else {
            held.remove(mob.getUUID());
        }
    }

    public void release(Entity entity) {
        if (entity != null) {
            moves.remove(entity.getUUID());
        }
    }

    public boolean movesWhileTalking(UUID mob) {
        Move move = moves.get(mob);
        return move != null && move.whileTalking;
    }

    public void forget(UUID entity) {
        moves.remove(entity);
        held.remove(entity);
    }

    public void clear() {
        moves.clear();
        held.clear();
    }

    public void tick(MinecraftServer server) {
        if (held.isEmpty() && moves.isEmpty()) {
            return;
        }
        Iterator<UUID> holds = held.iterator();
        while (holds.hasNext()) {
            Mob mob = find(server, holds.next());
            if (mob == null) {
                holds.remove();
            } else if (!talk.isTalking(mob)) {
                mob.getNavigation().stop();
            }
        }
        Iterator<Map.Entry<UUID, Move>> entries = moves.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<UUID, Move> entry = entries.next();
            Mob mob = find(server, entry.getKey());
            if (mob == null) {
                entries.remove();
                continue;
            }
            Move move = entry.getValue();
            if (talk.isTalking(mob) && !move.whileTalking) {
                continue;
            }
            double distance = new Vec3(mob.getX(), mob.getY(), mob.getZ()).distanceTo(move.target);
            if (distance <= ARRIVED || !move.progress(distance)) {
                entries.remove();
                continue;
            }
            steer(mob, move);
        }
    }

    private static void steer(Mob mob, Move move) {
        if (usesBrain(mob)) {
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                    new WalkTarget(new net.minecraft.world.phys.Vec3(move.target.x(), move.target.y(), move.target.z()), (float) move.speed,
                            CLOSE_ENOUGH));
            return;
        }
        if (mob instanceof TalkboxNpcEntity) {
            return;
        }
        net.minecraft.world.level.pathfinder.Path path = mob.getNavigation().getPath();
        boolean retarget = path == null || mob.getNavigation().isDone() || path.getTarget().distToCenterSqr(move.target.x(), move.target.y(),
                move.target.z()) > RETARGET * RETARGET + 1;
        if (retarget && move.retries()) {
            mob.getNavigation().moveTo(move.target.x(), move.target.y(), move.target.z(), move.speed);
        }
    }

    private static boolean usesBrain(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED);
    }

    private static Mob find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof Mob mob && mob.isAlive()) {
                return mob;
            }
        }
        return null;
    }
}
