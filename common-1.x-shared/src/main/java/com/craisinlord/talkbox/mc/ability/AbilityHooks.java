package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.Vec3;

public final class AbilityHooks {
    public interface Flight {
        boolean handles(Entity mount);

        void prepare(Mob mount, LivingEntity rider);

        void steer(Mob mount, LivingEntity rider, Vec3 target, double speed, boolean land);

        void hover(Mob mount, LivingEntity rider);

        boolean breathe(Mob mount, LivingEntity rider, Entity target);
    }

    public interface Caster {
        boolean cast(LivingEntity caster, SpellCast cast, LivingEntity target, Vec3 at, boolean cosmetic);
    }

    public interface Melee {
        double reach(LivingEntity attacker, ItemStack weapon);

        boolean attack(LivingEntity attacker, ItemStack weapon, Entity target, float damage);
    }

    public interface Moves {
        boolean open(LivingEntity attacker, ItemStack weapon, Entity target, float damage, Predicate<Entity> foes);

        void landed(LivingEntity attacker, ItemStack weapon, Entity target, float damage, Predicate<Entity> foes);
    }

    public interface Seats {
        boolean board(LivingEntity rider, Vec3 near, double radius);
    }

    public interface Ships {
        boolean pilot(LivingEntity pilot, Vec3 target, PilotOrder order, boolean instant);

        Optional<Boolean> arrived(Entity pilot, Vec3 target);

        boolean release(Entity pilot);

        boolean piloting(Entity pilot);

        List<String> describe(ServerLevel level, Vec3 at);

        boolean rename(ServerLevel level, Vec3 at, String name);

        Assembly assemble(ServerLevel level, StructurePiece piece, String name);

        boolean moor(ServerLevel level, Vec3 at, boolean moored);
    }

    public record Assembly(boolean done, String message) {}

    public interface Pets {
        boolean handles(Entity pet);

        void adopt(Entity pet, LivingEntity owner);
    }

    public interface Waystones {
        Optional<Vec3> near(ServerLevel level, Vec3 pos, double radius);
    }

    public interface Curios {
        void equip(LivingEntity wearer, List<CurioSpec> curios, java.util.function.Function<CurioSpec, ItemStack> stacks);
    }

    private static final List<Flight> FLIGHTS = new CopyOnWriteArrayList<>();
    private static final Map<SpellCast.System, Caster> CASTERS = new ConcurrentHashMap<>();
    private static final List<Seats> SEATS = new CopyOnWriteArrayList<>();
    private static final List<Pets> PETS = new CopyOnWriteArrayList<>();
    private static volatile Melee melee;
    private static volatile Moves moves;
    private static volatile Waystones waystones;
    private static volatile Curios curios;
    private static volatile Ships ships;

    private AbilityHooks() {}

    public static void flight(Flight hook) {
        FLIGHTS.add(hook);
    }

    public static void caster(SpellCast.System system, Caster hook) {
        CASTERS.put(system, hook);
    }

    public static void seats(Seats hook) {
        SEATS.add(hook);
    }

    public static void pets(Pets hook) {
        PETS.add(hook);
    }

    public static void melee(Melee hook) {
        melee = hook;
    }

    public static void moves(Moves hook) {
        moves = hook;
    }

    public static void waystones(Waystones hook) {
        waystones = hook;
    }

    public static void curios(Curios hook) {
        curios = hook;
    }

    public static Optional<Flight> flightFor(Entity mount) {
        for (Flight hook : FLIGHTS) {
            try {
                if (hook.handles(mount)) {
                    return Optional.of(hook);
                }
            } catch (RuntimeException | LinkageError e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static Optional<Caster> caster(SpellCast.System system) {
        return Optional.ofNullable(CASTERS.get(system));
    }

    public static List<Seats> seats() {
        return List.copyOf(SEATS);
    }

    public static Optional<Pets> petsFor(Entity pet) {
        for (Pets hook : PETS) {
            try {
                if (hook.handles(pet)) {
                    return Optional.of(hook);
                }
            } catch (RuntimeException | LinkageError e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static Optional<Melee> melee() {
        return Optional.ofNullable(melee);
    }

    public static Optional<Moves> moves() {
        return Optional.ofNullable(moves);
    }

    public static Optional<Waystones> waystones() {
        return Optional.ofNullable(waystones);
    }

    public static void ships(Ships hook) {
        ships = hook;
    }

    public static Optional<Ships> ships() {
        return Optional.ofNullable(ships);
    }

    public static Optional<Curios> curios() {
        return Optional.ofNullable(curios);
    }
}
