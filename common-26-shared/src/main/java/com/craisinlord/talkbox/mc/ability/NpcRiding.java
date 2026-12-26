package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.mc.combat.CombatTags;
import com.craisinlord.talkbox.mc.combat.NpcCombat;
import com.craisinlord.talkbox.mc.server.EntityActions;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class NpcRiding {
    public static final double FLY_ARRIVAL = 3.5;
    public static final double LAND_ARRIVAL = 2.5;
    private static final int RECONCILE_TICKS = 20;
    private static final int GROUND_REPATH_TICKS = 10;
    private static final double GENERIC_FLY_SPEED = 0.45;
    private static final double COMBAT_RADIUS = 10.0;
    private static final double COMBAT_HEIGHT = 8.0;
    private static final double ESCORT_RADIUS = 12.0;
    private static final double ESCORT_HEIGHT = 12.0;
    private static final int BREATH_EVERY = 120;
    private static final int BREATH_FOR = 70;
    private static final double STUCK_DISTANCE = 24.0;
    private static final double STUCK_PROGRESS = 2.0;
    private static final double STUCK_DRIFT = 10.0;
    private static final int STUCK_TICKS = 100;
    private static final int RETURN_RETRY_TICKS = 20;
    private static final double RETURN_GAP = 1.0;
    private static final double[] RETURN_HEIGHTS = {0.5, 3.0, 6.0, 9.0};
    private static final int[] RETURN_TURNS = {180, 135, 225, 90, 270, 45, 315, 0};

    private enum Kind { FLY, CIRCLE, HOVER }

    private static final class Order {
        private final Kind kind;
        private final Vec3 target;
        private final double speed;
        private final boolean land;
        private final double radius;
        private final double height;
        private final long until;
        private double angle;

        private Order(Kind kind, Vec3 target, double speed, boolean land, double radius, double height, long until, double angle) {
            this.kind = kind;
            this.target = target;
            this.speed = speed;
            this.land = land;
            this.radius = radius;
            this.height = height;
            this.until = until;
            this.angle = angle;
        }
    }

    private final LivingEntity npc;
    private MountSpec spec;
    private MountSpec override;
    private boolean dismissed;
    private Order order;
    private int reconcileIn;
    private int repathIn;
    private int combatTicks;
    private boolean breathing;
    private boolean combatOrder;
    private int stuckTicks;
    private double stuckDistance;
    private Vec3 stuckAt;

    public NpcRiding(LivingEntity npc) {
        this.npc = npc;
    }

    public void setSpec(MountSpec replacement) {
        if (sameSpec(spec, replacement)) {
            return;
        }
        spec = replacement;
        if (override == null) {
            replaceIfDifferent(replacement);
        }
        reconcileIn = 0;
    }

    public MountSpec active() {
        return override != null ? override : spec;
    }

    public boolean mount(MountSpec replacement) {
        dismissed = false;
        if (replacement != null) {
            override = replacement;
            replaceIfDifferent(replacement);
        }
        if (active() == null) {
            return false;
        }
        reconcileIn = 0;
        reconcile();
        return npc.getVehicle() != null;
    }

    public boolean dismount(boolean remove) {
        Entity vehicle = npc.getVehicle();
        dismissed = true;
        order = null;
        if (vehicle == null) {
            return false;
        }
        npc.stopRiding();
        if (remove && Companions.ownedBy(vehicle, npc, AbilityTags.MOUNT)) {
            vehicle.discard();
        } else if (vehicle instanceof Mob mob) {
            mob.setNoGravity(false);
        }
        return true;
    }

    public Mob mountEntity() {
        return npc.getVehicle() instanceof Mob mob ? mob : null;
    }

    public boolean flying() {
        Mob mount = mountEntity();
        return mount != null && canFly(mount);
    }

    public boolean fly(Vec3 target, double speed, boolean land) {
        Mob mount = mountEntity();
        if (mount == null) {
            return false;
        }
        combatOrder = false;
        order = new Order(Kind.FLY, target, speed, land, 0, 0, Long.MAX_VALUE, 0);
        repathIn = 0;
        return true;
    }

    public boolean circle(Vec3 center, double radius, double height, int ticks, double speed) {
        Mob mount = mountEntity();
        if (mount == null) {
            return false;
        }
        combatOrder = false;
        double start = Math.atan2(mount.getZ() - center.z, mount.getX() - center.x);
        order = new Order(Kind.CIRCLE, center, speed, false, radius, height, npc.level().getGameTime() + Math.max(1, ticks), start);
        return true;
    }

    public Optional<Boolean> arrived(Vec3 target) {
        Mob mount = mountEntity();
        if (mount == null || order == null || order.kind != Kind.FLY) {
            return Optional.empty();
        }
        double distance = mount.position().distanceTo(target);
        boolean done = order.land ? distance <= LAND_ARRIVAL && (mount.onGround() || !canFly(mount)) : distance <= FLY_ARRIVAL;
        if (done) {
            order = order.land || !canFly(mount) ? null : new Order(Kind.HOVER, target, order.speed, false, 0, 0, Long.MAX_VALUE, 0);
            if (order == null) {
                mount.setNoGravity(false);
                mount.getNavigation().stop();
            }
        }
        return Optional.of(done);
    }

    public boolean teleport(double x, double y, double z) {
        Entity vehicle = npc.getVehicle();
        if (vehicle == null || !(vehicle instanceof Mob)) {
            return false;
        }
        vehicle.teleportTo(x, y, z);
        return true;
    }

    public void tick() {
        if (!(npc.level() instanceof ServerLevel)) {
            return;
        }
        if (--reconcileIn <= 0) {
            reconcileIn = RECONCILE_TICKS;
            reconcile();
        }
    }

    public void afterRide() {
        if (!(npc.level() instanceof ServerLevel)) {
            return;
        }
        Mob mount = mountEntity();
        if (mount == null) {
            order = null;
            return;
        }
        Optional<AbilityHooks.Flight> hook = AbilityHooks.flightFor(mount);
        if (order == null) {
            hook.ifPresent(flight -> {
                if (mount.isNoGravity() || !mount.onGround()) {
                    flight.hover(mount, npc);
                }
            });
            return;
        }
        Vec3 target = order.target;
        if (order.kind == Kind.CIRCLE) {
            if (npc.level().getGameTime() >= order.until) {
                order = canFly(mount) ? new Order(Kind.HOVER, mount.position(), order.speed, false, 0, 0, Long.MAX_VALUE, 0) : null;
                return;
            }
            double step = 0.4 * order.speed / Math.max(2.0, order.radius);
            order.angle += step;
            target = order.target.add(Math.cos(order.angle) * order.radius, order.height, Math.sin(order.angle) * order.radius);
        }
        if (order.kind == Kind.HOVER) {
            if (hook.isPresent()) {
                hook.get().hover(mount, npc);
            } else if (canFly(mount)) {
                mount.setNoGravity(true);
                mount.setDeltaMovement(mount.getDeltaMovement().scale(0.5));
            }
            return;
        }
        boolean landing = order.kind == Kind.FLY && order.land;
        if (hook.isPresent()) {
            hook.get().steer(mount, npc, target, order.speed, landing);
        } else if (canFly(mount)) {
            genericFly(mount, target, order.speed, landing);
        } else if (--repathIn <= 0) {
            repathIn = GROUND_REPATH_TICKS;
            mount.getNavigation().moveTo(target.x, target.y, target.z, order.speed);
        }
    }

    public boolean combat(Entity target, Entity leader) {
        Mob mount = mountEntity();
        if (mount == null || !canFly(mount)) {
            return false;
        }
        Entity focus = target != null ? target : leader;
        if (focus == null) {
            stopBreathing(mount);
            return true;
        }
        double radius = target != null ? COMBAT_RADIUS : ESCORT_RADIUS;
        double height = target != null ? COMBAT_HEIGHT : ESCORT_HEIGHT;
        if (order == null || order.kind != Kind.CIRCLE || !combatOrder || order.target.distanceTo(focus.position()) > 4.0) {
            double start = Math.atan2(mount.getZ() - focus.getZ(), mount.getX() - focus.getX());
            order = new Order(Kind.CIRCLE, focus.position(), 1.0, false, radius, height, Long.MAX_VALUE, order != null && combatOrder ? order.angle : start);
            combatOrder = true;
        }
        combatTicks++;
        if (target != null && combatTicks % BREATH_EVERY < BREATH_FOR) {
            breathing = true;
            AbilityHooks.flightFor(mount).ifPresent(flight -> flight.breathe(mount, npc, target));
        } else {
            stopBreathing(mount);
        }
        return true;
    }

    public boolean bringBack(Entity target, Entity leader) {
        Mob mount = mountEntity();
        if (leader == null || mount == null || !canFly(mount) || !(npc.level() instanceof ServerLevel level)) {
            stuckTicks = 0;
            stuckAt = null;
            return false;
        }
        Entity focus = target != null ? target : leader;
        double distance = mount.distanceTo(focus);
        if (distance <= STUCK_DISTANCE || mount.distanceTo(leader) <= STUCK_DISTANCE) {
            stuckTicks = 0;
            stuckAt = null;
            return false;
        }
        if (stuckAt == null || distance < stuckDistance - STUCK_PROGRESS || mount.position().distanceTo(stuckAt) > STUCK_DRIFT) {
            stuckTicks = 0;
            stuckAt = mount.position();
            stuckDistance = distance;
            return false;
        }
        if (++stuckTicks < STUCK_TICKS) {
            return false;
        }
        stuckTicks = STUCK_TICKS - RETURN_RETRY_TICKS;
        Vec3 spot = roomBeside(level, mount, leader, true);
        if (spot == null) {
            spot = roomBeside(level, mount, leader, false);
        }
        if (spot == null) {
            return false;
        }
        NpcCombat.escapeEffect(level, mount.position(), CombatSpec.Escape.PORTAL);
        mount.setDeltaMovement(Vec3.ZERO);
        teleport(spot.x, spot.y, spot.z);
        NpcCombat.escapeEffect(level, spot, CombatSpec.Escape.PORTAL);
        order = null;
        stuckTicks = 0;
        stuckAt = null;
        return true;
    }

    private static Vec3 roomBeside(ServerLevel level, Mob mount, Entity leader, boolean apart) {
        double side = mount.getBbWidth() / 2.0 + leader.getBbWidth() / 2.0 + RETURN_GAP;
        double facing = Math.toRadians(leader.getYRot() + 90.0F);
        for (double up : RETURN_HEIGHTS) {
            for (int turn : RETURN_TURNS) {
                double angle = facing + Math.toRadians(turn);
                Vec3 spot = leader.position().add(Math.cos(angle) * side, up, Math.sin(angle) * side);
                Vec3 middle = spot.add(0, mount.getBbHeight() / 2.0, 0);
                AABB room = mount.getBoundingBox().move(spot.subtract(mount.position()));
                if (level.noCollision(mount, room) && (!apart || level.getEntitiesOfClass(Mob.class, room).isEmpty())
                        && level.clip(new ClipContext(leader.getEyePosition(), middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, leader)).getType() == HitResult.Type.MISS) {
                    return spot;
                }
            }
        }
        return null;
    }

    private void stopBreathing(Mob mount) {
        if (!breathing) {
            return;
        }
        breathing = false;
        if (mount != null) {
            AbilityHooks.flightFor(mount).ifPresent(flight -> flight.breathe(mount, npc, null));
        }
    }

    public void endCombat() {
        stuckTicks = 0;
        stuckAt = null;
        stopBreathing(mountEntity());
        if (combatOrder) {
            combatOrder = false;
            Mob mount = mountEntity();
            order = mount != null && canFly(mount) ? new Order(Kind.HOVER, mount.position(), 1.0, false, 0, 0, Long.MAX_VALUE, 0) : null;
        }
    }

    public void remove() {
        Entity vehicle = npc.getVehicle();
        if (Companions.ownedBy(vehicle, npc, AbilityTags.MOUNT)) {
            npc.stopRiding();
            vehicle.discard();
        }
    }

    public void abandon() {
        remove();
        Entity left = Companions.find(npc, AbilityTags.MOUNT);
        if (left != null) {
            left.discard();
        }
    }

    private void reconcile() {
        MountSpec wanted = active();
        Entity vehicle = npc.getVehicle();
        boolean away = npc.entityTags().contains(CombatTags.AWAY) || npc.isInvisible();
        if (wanted == null || away) {
            if (Companions.ownedBy(vehicle, npc, AbilityTags.MOUNT)) {
                npc.stopRiding();
                vehicle.discard();
            }
            return;
        }
        if (dismissed || vehicle != null) {
            return;
        }
        Entity existing = Companions.find(npc, AbilityTags.MOUNT);
        if (existing != null && matches(existing, wanted)) {
            npc.startRiding(existing, true, true);
            return;
        }
        if (existing != null) {
            existing.discard();
        }
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        Entity spawned = Companions.spawn(level, wanted.entity(), wanted.nbt(), npc.position(), npc.getYRot(), npc, AbilityTags.MOUNT);
        if (spawned == null) {
            return;
        }
        prepare(spawned, wanted);
        npc.startRiding(spawned, true, true);
    }

    private void prepare(Entity entity, MountSpec wanted) {
        if (wanted.invulnerable()) {
            EntityActions.setInvulnerable(entity, true);
        }
        if (wanted.tame()) {
            if (entity instanceof TamableAnimal tamable) {
                tamable.setTame(true, false);
                tamable.setOwner(npc);
                tamable.setOrderedToSit(false);
                tamable.setInSittingPose(false);
            } else if (entity instanceof AbstractHorse horse) {
                horse.setTamed(true);
                horse.setOwner(npc);
                if (horse.canUseSlot(EquipmentSlot.SADDLE) && !horse.isSaddled()) {
                    horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                }
            }
        }
        if (entity instanceof Mob mob) {
            AbilityHooks.flightFor(mob).ifPresent(flight -> flight.prepare(mob, npc));
        }
    }

    private void replaceIfDifferent(MountSpec replacement) {
        Entity vehicle = npc.getVehicle();
        if (Companions.ownedBy(vehicle, npc, AbilityTags.MOUNT) && (replacement == null || !matches(vehicle, replacement))) {
            npc.stopRiding();
            vehicle.discard();
        }
    }

    private static boolean matches(Entity entity, MountSpec spec) {
        return net.minecraft.world.entity.EntityType.getKey(entity.getType()).toString().equals(spec.entity().toString());
    }

    private static boolean sameSpec(MountSpec a, MountSpec b) {
        return a == null ? b == null : a.equals(b);
    }

    public static boolean canFly(Mob mount) {
        return mount instanceof Ghast || mount instanceof Phantom || mount.getNavigation() instanceof FlyingPathNavigation
                || mount.isFlyingVehicle() || mount.isNoGravity() || AbilityHooks.flightFor(mount).isPresent();
    }

    private static void genericFly(Mob mount, Vec3 target, double speed, boolean land) {
        Vec3 delta = target.subtract(mount.position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (land && horizontal < 1.5) {
            mount.setNoGravity(false);
            mount.setDeltaMovement(mount.getDeltaMovement().multiply(0.5, 1.0, 0.5));
            return;
        }
        mount.setNoGravity(true);
        double length = delta.length();
        if (length < 1.0E-3) {
            mount.setDeltaMovement(Vec3.ZERO);
            return;
        }
        double pace = Math.min(length, GENERIC_FLY_SPEED * speed);
        Vec3 wanted = delta.scale(pace / length);
        mount.setDeltaMovement(mount.getDeltaMovement().scale(0.6).add(wanted.scale(0.4)));
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        mount.setYRot(yaw);
        mount.setYBodyRot(yaw);
        mount.setYHeadRot(yaw);
        mount.needsSync = true;
    }
}
