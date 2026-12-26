package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.SequenceActor;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class SequenceActors {
    public static final String EFFECT_NONE = "none";
    public static final double WALK_IN_SPEED = 0.8;

    public interface Host {
        default boolean enabled() {
            return true;
        }

        Optional<TbId> dimension(UUID player);

        Optional<String> spawn(TbId npc, TbId dimension, Vec3 pos, float yaw, boolean seat);

        Optional<NpcHandle> handle(String entity, TbId npc);

        void effect(TbId dimension, Vec3 pos, String effect);

        void remove(String entity, String effect);

        default Optional<Vec3> waystoneNear(TbId dimension, Vec3 pos) {
            return Optional.empty();
        }

        default boolean busyElsewhere(TbId npc) {
            return false;
        }

        default void warn(String message) {}
    }

    public record Spawned(String entity, TbId npc, boolean standIn, String effect) {}

    private final Host host;
    private final Map<UUID, List<Spawned>> runs = new LinkedHashMap<>();
    private final Map<TbId, Integer> away = new HashMap<>();
    private final Set<String> entities = new HashSet<>();

    public SequenceActors(Host host) {
        this.host = Objects.requireNonNull(host, "host");
    }

    public synchronized UUID bring(UUID player, SequenceDefinition definition, Map<String, NpcHandle> cast, EvalContext ctx, SequenceStage stage) {
        if (definition.actors().isEmpty()) {
            return null;
        }
        List<Spawned> spawned = new ArrayList<>();
        UUID key = UUID.randomUUID();
        runs.put(key, spawned);
        try {
            spawn(player, definition, cast, ctx, stage, spawned);
        } catch (RuntimeException e) {
            release(key);
            throw e;
        }
        if (spawned.isEmpty()) {
            runs.remove(key);
            return null;
        }
        return key;
    }

    private void spawn(UUID player, SequenceDefinition definition, Map<String, NpcHandle> cast, EvalContext ctx, SequenceStage stage,
            List<Spawned> spawned) {
        Map<String, StructureFrame> frames = new HashMap<>();
        Optional<TbId> dimension = host.dimension(player);
        for (SequenceActor actor : definition.actors().values()) {
            if (!passes(actor, ctx)) {
                cast.remove(actor.alias());
                continue;
            }
            if (actor.kind() == SequenceActor.Kind.NPC && !actor.staged() && cast.containsKey(actor.alias())
                    && host.handle(cast.get(actor.alias()).handle(), actor.npc()).isPresent()) {
                continue;
            }
            cast.remove(actor.alias());
            if (!host.enabled() || dimension.isEmpty()) {
                continue;
            }
            if (actor.standIn() && host.busyElsewhere(actor.npc())) {
                host.warn("Actor '" + actor.alias() + "' (" + actor.npc() + ") is away in a battle and does not come");
                continue;
            }
            Vec3 pos = place(actor.at(), player, cast, stage, frames);
            Vec3 look = place(actor.lookAt(), player, cast, stage, frames);
            Optional<Vec3> gate = walksIn(actor) ? host.waystoneNear(dimension.get(), pos) : Optional.empty();
            Vec3 from = gate.map(stone -> beside(stone, pos)).orElse(pos);
            Optional<String> entity = host.spawn(actor.npc(), dimension.get(), from, yaw(from, gate.isPresent() ? pos : look), actor.seated());
            if (entity.isEmpty()) {
                host.warn("Actor '" + actor.alias() + "' (" + actor.npc() + ") could not be spawned");
                continue;
            }
            spawned.add(new Spawned(entity.get(), actor.npc(), actor.standIn(), effect(actor.leave())));
            entities.add(entity.get());
            if (actor.standIn()) {
                away.merge(actor.npc(), 1, Integer::sum);
            }
            host.effect(dimension.get(), gate.orElse(pos), effect(actor.arrive()));
            host.handle(entity.get(), actor.npc()).ifPresent(handle -> {
                cast.put(actor.alias(), handle);
                if (actor.mount() != null) {
                    stage.mountNpc(handle, actor.mount());
                }
                if (gate.isPresent()) {
                    stage.moveNpc(handle, pos, WALK_IN_SPEED);
                } else if (actor.posed() && actor.mount() == null) {
                    stage.poseNpc(handle, actor.pose());
                }
            });
        }
    }

    public void release(UUID key) {
        List<Spawned> spawned;
        synchronized (this) {
            spawned = key == null ? null : runs.remove(key);
            if (spawned == null) {
                return;
            }
            for (Spawned each : spawned) {
                entities.remove(each.entity());
                if (each.standIn()) {
                    away.computeIfPresent(each.npc(), (npc, count) -> count > 1 ? count - 1 : null);
                }
            }
        }
        for (Spawned each : spawned) {
            host.remove(each.entity(), each.effect());
        }
    }

    public void releaseAll() {
        List<UUID> keys;
        synchronized (this) {
            keys = new ArrayList<>(runs.keySet());
        }
        keys.forEach(this::release);
    }

    public synchronized boolean isActor(String entity) {
        return entities.contains(entity);
    }

    public synchronized boolean isAway(TbId npc) {
        return away.containsKey(npc);
    }

    public synchronized int count() {
        return entities.size();
    }

    static String effect(SequenceActor.Arrival arrival) {
        return arrival == SequenceActor.Arrival.INSTANT ? EFFECT_NONE : arrival.key();
    }

    private static boolean walksIn(SequenceActor actor) {
        return actor.arrive() == SequenceActor.Arrival.WAYSTONE && !actor.seated() && !actor.staged();
    }

    static Vec3 beside(Vec3 waystone, Vec3 goal) {
        double dx = goal.x() - waystone.x();
        double dz = goal.z() - waystone.z();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-3) {
            return waystone.add(new Vec3(0, 0, 1.5));
        }
        return waystone.add(new Vec3(dx / length * 1.5, 0, dz / length * 1.5));
    }

    private static boolean passes(SequenceActor actor, EvalContext ctx) {
        if (ctx == null) {
            return true;
        }
        try {
            return actor.when().test(ctx);
        } catch (RuntimeException e) {
            return false;
        }
    }

    static float yaw(Vec3 from, Vec3 to) {
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        if (dx * dx + dz * dz < 1.0E-6) {
            return 0F;
        }
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    static final String PIECE_KEY = "@piece ";

    static Vec3 shipPoint(Anchor anchor, UUID player, SequenceStage stage, Consumer<String> warnings) {
        String ship = anchor.shipName().orElse("");
        return ShipFrames.resolve(null, ship, anchor.offset()).orElseGet(() -> {
            warnings.accept("Ship '" + ship + "' is not loaded; framing the player instead");
            return stage.playerPosition(player);
        });
    }

    static Vec3 place(Anchor anchor, UUID player, Map<String, NpcHandle> cast, SequenceStage stage, Map<String, StructureFrame> frames) {
        switch (anchor.kind()) {
            case SHIP:
                return shipPoint(anchor, player, stage, message -> {});
            case WORLD:
                return anchor.offset();
            case PLAYER:
                return stage.playerPosition(player).add(anchor.offset());
            case STRUCTURE:
                String selector = anchor.structureSelector().orElse("");
                StructureFrame frame = frames.computeIfAbsent(selector, key -> stage.structureAt(player, key.isEmpty() ? null : key)
                        .orElseGet(() -> StructureFrame.around(stage.playerPosition(player))));
                return frame.point(anchor.offset(), anchor.scale());
            case PIECE:
                String piece = anchor.pieceSelector().orElse("");
                StructureFrame pieceFrame = frames.computeIfAbsent(PIECE_KEY + piece, key -> stage.pieceAt(player, piece.isEmpty() ? null : piece)
                        .orElseGet(() -> StructureFrame.around(stage.playerPosition(player))));
                return pieceFrame.point(anchor.offset(), anchor.scale());
            default:
                NpcHandle handle = cast.get(anchor.participant());
                Optional<Vec3> base = handle == null ? Optional.empty() : stage.npcPosition(handle);
                return base.orElseGet(() -> stage.playerPosition(player)).add(anchor.offset());
        }
    }
}
