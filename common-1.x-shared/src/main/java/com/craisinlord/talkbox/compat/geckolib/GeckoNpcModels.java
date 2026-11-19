package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.client.entity.NpcModelBackend;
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
import net.minecraft.client.renderer.MultiBufferSource;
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
        return renderer != null && ((GeckoNpcModel) renderer.getGeoModel()).animations.has(ModelStates.SLEEP);
    }

    @Override
    public void render(TalkboxNpcEntity npc, NpcModelDefinition definition, ModelPlayback.Frame frame, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light) {
        GeckoNpcRenderer renderer = renderers.get(definition.id());
        GeckoNpc animated = animated(npc, (GeckoNpcModel) renderer.getGeoModel(), frame.nowMillis());
        animated.update(frame);
        if (npc.isInvisible()) {
            return;
        }
        float body = Mth.rotLerp(partialTick, npc.yBodyRotO, npc.yBodyRot);
        float head = Mth.rotLerp(partialTick, npc.yHeadRotO, npc.yHeadRot);
        boolean looks = !animated.playback.asleep();
        animated.headYaw = looks ? -Mth.wrapDegrees(head - body) * Mth.DEG_TO_RAD : 0f;
        animated.headPitch = looks ? -Mth.lerp(partialTick, npc.xRotO, npc.getXRot()) * Mth.DEG_TO_RAD : 0f;
        float scale = npc.npcScale();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180f - body));
        if (npc.deathTime > 0) {
            float fallen = Mth.sqrt(Math.max(0f, (npc.deathTime + partialTick - 1f) / DEATH_TICKS * DEATH_SPEED));
            pose.mulPose(Axis.ZP.rotationDegrees(Math.min(fallen, 1f) * DEATH_DEGREES));
        }
        renderer.draw(animated, pose, buffers, partialTick, light);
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
