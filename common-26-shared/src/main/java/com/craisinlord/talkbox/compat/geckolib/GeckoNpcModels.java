package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.client.entity.NpcModelBackend;
import com.craisinlord.talkbox.client.entity.PoseRotations;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.core.npc.model.ModelStates;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

public final class GeckoNpcModels implements NpcModelBackend {
    private static final float DEATH_TICKS = 20f;
    private static final float DEATH_SPEED = 1.6f;
    private static final float DEATH_DEGREES = 90f;

    private final Map<TbId, GeckoNpcRenderer> renderers = new HashMap<>();
    private final Map<Integer, GeckoNpc> npcs = new HashMap<>();

    @Override
    public void load(NpcModelDefinition definition) throws IOException {
        renderers.put(definition.id(), new GeckoNpcRenderer(GeckoNpcModel.load(definition)));
    }

    @Override
    public boolean liesDown(NpcModelDefinition definition) {
        GeckoNpcRenderer renderer = renderers.get(definition.id());
        return renderer != null && renderer.npcModel().animations.has(ModelStates.SLEEP);
    }

    @Override
    public Object extract(TalkboxNpcEntity npc, NpcModelDefinition definition, ModelPlayback.Frame frame, int light, float partialTick) {
        GeckoNpcRenderer renderer = renderers.get(definition.id());
        GeckoNpc animated = animated(npc, renderer.npcModel(), frame.nowMillis());
        animated.update(frame);
        animated.light = light;
        GeckoNpcState state = new GeckoNpcState();
        state.renderer = renderer;
        state.invisible = npc.isInvisible();
        state.scale = npc.npcScale();
        state.bodyYaw = Mth.rotLerp(partialTick, npc.yBodyRotO, npc.yBodyRot);
        if (!animated.playback.asleep()) {
            float head = Mth.rotLerp(partialTick, npc.yHeadRotO, npc.yHeadRot);
            state.headYaw = -Mth.wrapDegrees(head - state.bodyYaw) * Mth.DEG_TO_RAD;
            state.headPitch = -Mth.lerp(partialTick, npc.xRotO, npc.getXRot()) * Mth.DEG_TO_RAD;
        }
        if (npc.deathTime > 0) {
            float fallen = Mth.sqrt(Math.max(0f, (npc.deathTime + partialTick - 1f) / DEATH_TICKS * DEATH_SPEED));
            state.fallenDegrees = Math.min(fallen, 1f) * DEATH_DEGREES;
        }
        state.gesture = animated.playback.gesture();
        state.gestureWeight = animated.playback.gestureWeight();
        renderer.fillRenderState(animated, null, state, partialTick);
        return state;
    }

    @Override
    public void submit(Object extracted, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        GeckoNpcState state = (GeckoNpcState) extracted;
        if (state.invisible) {
            return;
        }
        pose.scale(state.scale, state.scale, state.scale);
        PoseRotations.rotate(pose, Axis.YP.rotationDegrees(180f - state.bodyYaw));
        if (state.fallenDegrees > 0f) {
            PoseRotations.rotate(pose, Axis.ZP.rotationDegrees(state.fallenDegrees));
        }
        state.renderer.performRenderPass(state, pose, collector, camera);
    }

    private GeckoNpc animated(TalkboxNpcEntity npc, GeckoNpcModel model, long now) {
        GeckoNpc animated = npcs.get(npc.getId());
        if (animated == null || animated.model != model || animated.npc != npc) {
            animated = new GeckoNpc(model, npc, now);
            npcs.put(npc.getId(), animated);
        }
        return animated;
    }

    @Override
    public boolean playGesture(Entity disguise, String gesture) {
        return GeckoGestures.play(disguise, gesture);
    }

    @Override
    public void stopGesture(Entity disguise) {
        GeckoGestures.stop(disguise);
    }

    @Override
    public void evict(int entityId) {
        npcs.remove(entityId);
    }

    @Override
    public void unloadAll() {
        renderers.clear();
        npcs.clear();
    }
}
