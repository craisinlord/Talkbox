package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.marker.HeadLayout;
import com.craisinlord.talkbox.core.client.npc.NpcSpeech;
import com.craisinlord.talkbox.core.gesture.client.ClientGestureModel;
import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.core.npc.model.ModelStates;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.core.npc.model.NpcModelParser;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class NpcModels {
    private static final String GECKOLIB = "geckolib";
    private static final String BACKEND = "com.craisinlord.talkbox.compat.geckolib.GeckoNpcModels";
    private static final float WALKING_SPEED = 0.05f;
    private static final int EVICT_TICKS = 100;

    private record DisguiseGesture(ClientGestureModel.Running running, Entity disguise, boolean played) {}

    private final TalkboxClientController controller;
    private final BooleanSupplier voicePlaying;
    private final Set<TbId> loaded = new HashSet<>();
    private final Set<TbId> rejected = new HashSet<>();
    private final Set<Integer> drawn = new HashSet<>();
    private final Map<Integer, DisguiseGesture> disguiseGestures = new HashMap<>();
    private final Map<EntityType<?>, String> disguiseTypeKeys = new IdentityHashMap<>();
    private NpcModelBackend backend;
    private boolean searched;
    private boolean missingReported;
    private int ticks;

    public NpcModels(TalkboxClientController controller, BooleanSupplier voicePlaying) {
        this.controller = controller;
        this.voicePlaying = voicePlaying;
    }

    public NpcModelDefinition modelOf(TalkboxNpcEntity npc) {
        TbId id = npc.modelId();
        if (id == null || rejected.contains(id)) {
            return null;
        }
        if (backend() == null) {
            if (!missingReported) {
                missingReported = true;
                Talkbox.LOGGER.warn("The NPC model {} needs GeckoLib; NPCs with models show their disguise or skin instead", id);
            }
            return null;
        }
        NpcModelDefinition definition = controller.content().findModel(id).orElse(null);
        if (definition == null) {
            reject(id, "there is no readable assets/" + id.namespace() + "/" + NpcModelParser.FOLDER + id.path() + ".json", null);
            return null;
        }
        return loaded.contains(id) || load(definition) ? definition : null;
    }

    private boolean load(NpcModelDefinition definition) {
        try {
            backend.load(definition);
            loaded.add(definition.id());
            return true;
        } catch (IOException | RuntimeException | LinkageError e) {
            reject(definition.id(), "it could not be loaded", e);
            return false;
        }
    }

    public void failed(NpcModelDefinition definition, Throwable error) {
        reject(definition.id(), "it failed", error);
    }

    private void reject(TbId id, String reason, Throwable error) {
        if (rejected.add(id)) {
            String message = "Talkbox does not draw the NPC model " + id + " until resources are reloaded: " + reason;
            if (error == null) {
                Talkbox.LOGGER.error(message);
            } else {
                Talkbox.LOGGER.error(message, error);
            }
        }
    }

    public NpcModelBackend backend() {
        if (!searched) {
            searched = true;
            try {
                if (Talkbox.runtime().loader().isModLoaded(GECKOLIB)) {
                    backend = (NpcModelBackend) Class.forName(BACKEND).getDeclaredConstructor().newInstance();
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                missingReported = true;
                Talkbox.LOGGER.error("Talkbox cannot use this version of GeckoLib; NPC models are off", e);
            }
        }
        return backend;
    }

    public ModelPlayback.Frame frame(TalkboxNpcEntity npc) {
        long now = controller.nowMillis();
        drawn.add(npc.getId());
        boolean talking = NpcSpeech.speaking(controller.conversation(), voicePlaying.getAsBoolean(), controller.barks(), npc.getId(),
                npc.getStringUUID(), now);
        boolean moving = npc.walkAnimation.speed() > WALKING_SPEED && !Minecraft.getInstance().isPaused();
        return new ModelPlayback.Frame(npc.effectivePose(), moving, talking,
                controller.gestures().running(npc.getStringUUID()), now);
    }

    public float labelHeight(TalkboxNpcEntity npc, NpcModelDefinition definition) {
        if (ModelStates.SLEEP.equals(ModelStates.pose(npc.effectivePose())) && liesDown(definition)) {
            return NpcBodyRenderer.SLEEP_LABEL_HEIGHT;
        }
        return definition.labelHeight() > 0f ? definition.labelHeight() * npc.npcScale() : npc.getBbHeight();
    }

    public AABB bounds(TalkboxNpcEntity npc) {
        return npc.getBoundingBox().inflate(height(npc));
    }

    private boolean liesDown(NpcModelDefinition definition) {
        return backend.liesDown(definition);
    }

    public float eyeHeight(Entity entity) {
        if (!(entity instanceof TalkboxNpcEntity npc)) {
            return entity.getEyeHeight();
        }
        NpcModelDefinition definition = modelOf(npc);
        if (definition != null) {
            return definition.eyeHeight() <= 0f ? entity.getEyeHeight() : definition.eyeHeight() * npc.npcScale();
        }
        Entity disguise = TalkboxClient.state().disguises().dummyFor(npc);
        return disguise == null ? entity.getEyeHeight() : disguise.getEyeHeight() * npc.npcScale();
    }

    public float height(Entity entity) {
        if (!(entity instanceof TalkboxNpcEntity npc)) {
            return entity.getBbHeight();
        }
        NpcModelDefinition definition = modelOf(npc);
        if (definition != null) {
            return definition.labelHeight() <= 0f ? entity.getBbHeight() : definition.labelHeight() * npc.npcScale();
        }
        Entity disguise = TalkboxClient.state().disguises().dummyFor(npc);
        return disguise == null ? entity.getBbHeight() : disguise.getBbHeight() * npc.npcScale();
    }

    public float width(Entity entity) {
        Entity disguise = entity instanceof TalkboxNpcEntity npc && modelOf(npc) == null ? TalkboxClient.state().disguises().dummyFor(npc) : null;
        return disguise == null ? entity.getBbWidth() : disguise.getBbWidth() * ((TalkboxNpcEntity) entity).npcScale();
    }

    public float disguiseLabelHeight(TalkboxNpcEntity npc, Entity disguise) {
        String type = disguiseTypeKeys.computeIfAbsent(disguise.getType(), t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString());
        return (disguise.getBbHeight() + HeadLayout.headroom(type)) * npc.npcScale();
    }

    public boolean playsGesture(TalkboxNpcEntity npc, Entity disguise) {
        Optional<ClientGestureModel.Running> running = controller.gestures().running(npc.getStringUUID());
        DisguiseGesture last = disguiseGestures.get(npc.getId());
        if (running.isEmpty()) {
            if (last != null) {
                disguiseGestures.remove(npc.getId());
                if (last.played() && controller.nowMillis() < last.running().startMillis() + last.running().durationMillis()) {
                    stop(last.disguise());
                }
            }
            return false;
        }
        if (last != null && last.disguise() == disguise && last.running().equals(running.get())) {
            return last.played();
        }
        boolean played = play(disguise, running.get().gesture());
        disguiseGestures.put(npc.getId(), new DisguiseGesture(running.get(), disguise, played));
        return played;
    }

    private boolean play(Entity disguise, String gesture) {
        NpcModelBackend models = backend();
        try {
            return models != null && models.playGesture(disguise, gesture);
        } catch (RuntimeException | LinkageError e) {
            Talkbox.LOGGER.debug("Talkbox could not play the gesture {} on {}", gesture, disguise, e);
            return false;
        }
    }

    private void stop(Entity disguise) {
        try {
            backend.stopGesture(disguise);
        } catch (RuntimeException | LinkageError e) {
            Talkbox.LOGGER.debug("Talkbox could not stop the gesture of {}", disguise, e);
        }
    }

    public void tick(Level level) {
        if (level == null || drawn.isEmpty() && disguiseGestures.isEmpty() || ++ticks % EVICT_TICKS != 0) {
            return;
        }
        disguiseGestures.keySet().removeIf(id -> level.getEntity(id) == null);
        for (Iterator<Integer> ids = drawn.iterator(); ids.hasNext();) {
            int id = ids.next();
            if (level.getEntity(id) == null) {
                ids.remove();
                backend.evict(id);
            }
        }
    }

    public void reload() {
        loaded.clear();
        rejected.clear();
        clear();
        if (backend != null) {
            backend.unloadAll();
        }
    }

    public void clear() {
        disguiseGestures.clear();
        if (backend != null) {
            drawn.forEach(backend::evict);
        }
        drawn.clear();
    }
}
