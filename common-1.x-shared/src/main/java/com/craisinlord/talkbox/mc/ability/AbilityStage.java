package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.server.McPieces;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.Vec3;

public final class AbilityStage {
    public static final String EFFECT_WAYSTONE = "waystone";
    public static final double WAYSTONE_SEARCH = 32.0;
    private static final int WAYSTONE_PARTICLES = 128;
    private static final int SWEEP_TICKS = 1200;
    private static final int SWEEP_OFFSET = 100;

    private AbilityStage() {}

    public static void apply(Entity entity, NpcAbilities abilities) {
        if (!(entity instanceof TalkboxNpcEntity npc)) {
            return;
        }
        NpcAbilities next = abilities == null ? NpcAbilities.NONE : abilities;
        npc.riding().setSpec(next.mount());
        npc.companion().setSpec(next.pet());
        equipCurios(npc, next.curios());
    }

    private static void equipCurios(TalkboxNpcEntity npc, List<CurioSpec> curios) {
        AbilityHooks.curios().ifPresent(hook -> {
            try {
                hook.equip(npc, curios, AbilityStage::stack);
            } catch (RuntimeException | LinkageError e) {
                Talkbox.LOGGER.warn("Talkbox could not put curios on {}: {}", npc.npcId(), e.toString());
            }
        });
    }

    private static ItemStack stack(CurioSpec spec) {
        if (!Talkbox.isInitialized()) {
            return ItemStack.EMPTY;
        }
        return Talkbox.runtime().platform().flatMap(platform -> platform.itemMatching().template(spec.item()))
                .map(template -> template.copyWithCount(spec.item().count())).orElse(ItemStack.EMPTY);
    }

    public static boolean mount(Entity entity, MountSpec spec) {
        return entity instanceof TalkboxNpcEntity npc && npc.riding().mount(spec);
    }

    public static boolean dismount(Entity entity, boolean remove) {
        releaseShip(entity);
        if (entity instanceof TalkboxNpcEntity npc) {
            return npc.riding().dismount(remove);
        }
        if (entity.isPassenger()) {
            entity.stopRiding();
            return true;
        }
        return false;
    }

    public static boolean fly(Entity entity, Vec3 target, double speed, boolean land) {
        return entity instanceof TalkboxNpcEntity npc && npc.riding().fly(target, speed, land);
    }

    public static boolean circle(Entity entity, Vec3 center, double radius, double height, int ticks, double speed) {
        return entity instanceof TalkboxNpcEntity npc && npc.riding().circle(center, radius, height, ticks, speed);
    }

    public static Optional<Boolean> arrived(Entity entity, Vec3 target) {
        Optional<AbilityHooks.Ships> ships = AbilityHooks.ships();
        if (ships.isPresent()) {
            try {
                Optional<Boolean> piloted = ships.get().arrived(entity, target);
                if (piloted.isPresent()) {
                    return piloted;
                }
            } catch (RuntimeException | LinkageError e) {
                Talkbox.LOGGER.warn("Talkbox could not check the ship of {}: {}", entity, e.toString());
            }
        }
        return entity instanceof TalkboxNpcEntity npc ? npc.riding().arrived(target) : Optional.empty();
    }

    public static AbilityHooks.Assembly assembleShip(ServerLevel level, BlockPos near, String piece, String name) {
        Optional<AbilityHooks.Ships> ships = AbilityHooks.ships();
        if (ships.isEmpty()) {
            return new AbilityHooks.Assembly(false, "Ships need Create Aeronautics.");
        }
        Optional<StructurePiece> found = McPieces.pieceNear(level, near, piece);
        if (found.isEmpty()) {
            return new AbilityHooks.Assembly(false, piece == null ? "You are not inside a structure piece." : "No piece '" + piece + "' is near.");
        }
        try {
            return ships.get().assemble(level, found.get(), name);
        } catch (RuntimeException | LinkageError e) {
            Talkbox.LOGGER.warn("Talkbox could not assemble a ship: {}", e.toString());
            return new AbilityHooks.Assembly(false, "The ship could not be assembled: " + e.getMessage());
        }
    }

    public static boolean piloting(Entity entity) {
        Optional<AbilityHooks.Ships> ships = AbilityHooks.ships();
        try {
            return ships.isPresent() && ships.get().piloting(entity);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public static boolean pilot(Entity entity, Vec3 target, PilotOrder order, boolean instant) {
        Optional<AbilityHooks.Ships> ships = AbilityHooks.ships();
        if (!(entity instanceof LivingEntity living) || ships.isEmpty()) {
            return false;
        }
        try {
            return ships.get().pilot(living, target, order, instant);
        } catch (RuntimeException | LinkageError e) {
            Talkbox.LOGGER.warn("Talkbox could not fly a ship with {}: {}", entity, e.toString());
            return false;
        }
    }

    private static void releaseShip(Entity entity) {
        AbilityHooks.ships().ifPresent(ships -> {
            try {
                ships.release(entity);
            } catch (RuntimeException | LinkageError e) {
                Talkbox.LOGGER.warn("Talkbox could not release the ship of {}: {}", entity, e.toString());
            }
        });
    }

    public static boolean teleport(Entity entity, double x, double y, double z) {
        return entity instanceof TalkboxNpcEntity npc && npc.riding().teleport(x, y, z);
    }

    public static boolean cast(Entity caster, SpellCast cast, Entity target, Vec3 at, boolean cosmetic) {
        if (!(caster instanceof LivingEntity living)) {
            return false;
        }
        Optional<AbilityHooks.Caster> hook = AbilityHooks.caster(cast.system());
        if (hook.isEmpty()) {
            return false;
        }
        try {
            return hook.get().cast(living, cast, target instanceof LivingEntity victim ? victim : null, at, cosmetic);
        } catch (RuntimeException | LinkageError e) {
            Talkbox.LOGGER.warn("Talkbox could not cast {}: {}", cast.describe(), e.toString());
            return false;
        }
    }

    public static boolean board(Entity entity, Vec3 near, double radius) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        for (AbilityHooks.Seats seats : AbilityHooks.seats()) {
            try {
                if (seats.board(living, near, radius)) {
                    return true;
                }
            } catch (RuntimeException | LinkageError e) {
                Talkbox.LOGGER.warn("Talkbox could not seat {}: {}", entity, e.toString());
            }
        }
        return false;
    }

    public static Optional<Vec3> waystoneNear(ServerLevel level, Vec3 pos, double radius) {
        Optional<AbilityHooks.Waystones> hook = AbilityHooks.waystones();
        if (hook.isEmpty()) {
            return Optional.empty();
        }
        try {
            return hook.get().near(level, pos, radius);
        } catch (RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }

    public static boolean effect(ServerLevel level, Vec3 at, String style) {
        if (!EFFECT_WAYSTONE.equals(style)) {
            return false;
        }
        level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, WAYSTONE_PARTICLES, 0.5, 1.0, 0.5, 0.6);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, WAYSTONE_PARTICLES / 4, 0.3, 0.8, 0.3, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRAVEL, SoundSource.NEUTRAL, 0.25F, 1.2F);
        return true;
    }

    public static void sweep(MinecraftServer server) {
        long tick = server.getTickCount();
        if (tick % SWEEP_TICKS != SWEEP_OFFSET) {
            return;
        }
        List<Entity> orphans = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (Companions.orphan(entity) || Companions.duplicate(entity)) {
                    orphans.add(entity);
                }
            }
        }
        orphans.forEach(Entity::discard);
    }
}
