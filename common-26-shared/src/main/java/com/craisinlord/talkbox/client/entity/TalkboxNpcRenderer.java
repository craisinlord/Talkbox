package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Supplier;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;

public final class TalkboxNpcRenderer extends DisguiseCulledRenderer<NpcRenderState> {
    private final Supplier<NpcSkinCache> skins = () -> TalkboxClient.state().skins();
    private final NpcBodyRenderer wide;
    private final NpcBodyRenderer slim;
    private final NpcLabelRenderer labels;

    public TalkboxNpcRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.wide = new NpcBodyRenderer(context, false, skins);
        this.slim = new NpcBodyRenderer(context, true, skins);
        this.labels = new NpcLabelRenderer(context.getFont());
        this.shadowRadius = NpcBodyRenderer.SHADOW_RADIUS;
    }

    @Override
    public NpcRenderState createRenderState() {
        return new NpcRenderState();
    }

    @Override
    public void extractRenderState(TalkboxNpcEntity entity, NpcRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.slimSkin = skins.get().resolve(entity.skin(), entity.slimArms()).slim();
        extractModel(entity, state, partialTick);
        Entity disguise = state.model == null ? TalkboxClient.state().disguises().dummyFor(entity) : null;
        state.disguise = null;
        if (disguise != null) {
            try {
                EntityRenderer<? super Entity, ?> renderer = entityRenderDispatcher.getRenderer(disguise);
                state.disguise = renderer.createRenderState(disguise, partialTick);
            } catch (RuntimeException e) {
                TalkboxClient.state().disguises().failed(disguise, e);
                disguise = null;
            }
        }
        state.disguised = disguise;
        if (disguise == null && state.model == null) {
            (state.slimSkin ? slim : wide).extractRenderState(entity, state.body, partialTick);
        }
        state.labelHeight = entity.getBbHeight();
        if (NpcPose.parse(entity.effectivePose()) == NpcPose.SLEEP) {
            state.labelHeight = NpcBodyRenderer.SLEEP_LABEL_HEIGHT;
        }
        if (disguise != null) {
            float swing = NpcGestures.swing(entity);
            if (!TalkboxClient.state().models().playsGesture(entity, disguise) && swing >= 0f) {
                DisguiseSwing.apply(state.disguise, swing);
            }
            state.labelHeight = TalkboxClient.state().models().disguiseLabelHeight(entity, disguise);
            state.disguiseScale = entity.npcScale();
        }
        if (state.model != null) {
            state.labelHeight = TalkboxClient.state().models().labelHeight(entity, state.model);
        }
        labels.extract(entity, state, entityRenderDispatcher.distanceToSqr(entity), partialTick);
    }

    private static void extractModel(TalkboxNpcEntity entity, NpcRenderState state, float partialTick) {
        NpcModels models = TalkboxClient.state().models();
        state.model = models.modelOf(entity);
        state.modelState = null;
        if (state.model == null) {
            return;
        }
        try {
            state.modelState = models.backend().extract(entity, state.model, models.frame(entity), state.lightCoords, partialTick);
            state.modelShadow = state.model.shadow() * entity.npcScale();
        } catch (RuntimeException | LinkageError e) {
            models.failed(state.model, e);
            state.model = null;
        }
    }

    @Override
    protected float getShadowRadius(NpcRenderState state) {
        return state.model == null ? super.getShadowRadius(state) : state.modelShadow;
    }

    private static PoseStack copy(PoseStack pose) {
        PoseStack own = new PoseStack();
        own.last().pose().set(pose.last().pose());
        own.last().normal().set(pose.last().normal());
        return own;
    }

    @Override
    public void submit(NpcRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.model != null) {
            NpcModels models = TalkboxClient.state().models();
            try {
                models.backend().submit(state.modelState, copy(pose), collector, camera);
            } catch (RuntimeException | LinkageError e) {
                models.failed(state.model, e);
            }
        } else if (state.disguise != null) {
            PoseStack own = copy(pose);
            state.disguise.outlineColor = state.outlineColor;
            own.scale(state.disguiseScale, state.disguiseScale, state.disguiseScale);
            try {
                entityRenderDispatcher.getRenderer(state.disguise).submit(state.disguise, own, collector, camera);
            } catch (RuntimeException e) {
                TalkboxClient.state().disguises().failed(state.disguised, e);
            }
        } else {
            (state.slimSkin ? slim : wide).submit(state.body, pose, collector, camera);
        }
        labels.submit(state, pose, collector, camera);
    }
}
