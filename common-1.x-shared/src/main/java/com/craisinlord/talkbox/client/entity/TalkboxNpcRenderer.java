package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Supplier;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;

public final class TalkboxNpcRenderer extends EntityRenderer<TalkboxNpcEntity> {
    private final Supplier<NpcSkinCache> skins = () -> TalkboxClient.state().skins();
    private final NpcBodyRenderer wide;
    private final NpcBodyRenderer slim;
    private final NpcLabelRenderer labels;
    private final ArmedVillagerRenderer armed;

    public TalkboxNpcRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.wide = new NpcBodyRenderer(context, false, skins);
        this.slim = new NpcBodyRenderer(context, true, skins);
        this.labels = new NpcLabelRenderer(context.getEntityRenderDispatcher(), context.getFont());
        this.armed = new ArmedVillagerRenderer(context);
        this.shadowRadius = NpcBodyRenderer.SHADOW_RADIUS;
    }

    @Override
    public boolean shouldRender(TalkboxNpcEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) {
            return true;
        }
        NpcModels models = TalkboxClient.state().models();
        NpcModelDefinition model = models.modelOf(entity);
        if (model != null) {
            return entity.shouldRender(x, y, z) && frustum.isVisible(models.bounds(entity));
        }
        Entity disguise = TalkboxClient.state().disguises().dummyFor(entity);
        try {
            return disguise != null && entityRenderDispatcher.getRenderer(disguise).shouldRender(disguise, frustum, x, y, z);
        } catch (RuntimeException e) {
            TalkboxClient.state().disguises().failed(disguise, e);
            return false;
        }
    }

    @Override
    public void render(TalkboxNpcEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light) {
        NpcModels models = TalkboxClient.state().models();
        NpcModelDefinition model = models.modelOf(entity);
        boolean modelDrawn = model != null && drawn(models, model, entity, partialTick, pose, buffers, light);
        Entity disguise = modelDrawn ? null : TalkboxClient.state().disguises().dummyFor(entity);
        float labelHeight = entity.getBbHeight();
        shadowRadius = modelDrawn ? model.shadow() * entity.npcScale() : NpcBodyRenderer.SHADOW_RADIUS;
        if (modelDrawn) {
            labelHeight = models.labelHeight(entity, model);
        } else if (disguise != null && drawn(entity, disguise, entity.npcScale(), yaw, partialTick, pose, buffers, light)) {
            labelHeight = models.disguiseLabelHeight(entity, disguise);
        } else {
            boolean useSlim = skins.get().resolve(entity.skin(), entity.slimArms()).slim();
            (useSlim ? slim : wide).render(entity, yaw, partialTick, pose, buffers, light);
            if (NpcPose.parse(entity.effectivePose()) == NpcPose.SLEEP) {
                labelHeight = NpcBodyRenderer.SLEEP_LABEL_HEIGHT;
            }
        }
        labels.render(entity, labelHeight, partialTick, pose, buffers, light);
    }

    private static boolean drawn(NpcModels models, NpcModelDefinition model, TalkboxNpcEntity entity, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light) {
        try {
            models.backend().render(entity, model, models.frame(entity), partialTick, copy(pose), buffers, light);
            return true;
        } catch (RuntimeException | LinkageError e) {
            models.failed(model, e);
            return false;
        }
    }

    private static PoseStack copy(PoseStack pose) {
        PoseStack own = new PoseStack();
        own.last().pose().set(pose.last().pose());
        own.last().normal().set(pose.last().normal());
        return own;
    }

    private boolean drawn(TalkboxNpcEntity npc, Entity disguise, float scale, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        PoseStack own = copy(pose);
        own.scale(scale, scale, scale);
        boolean fighting = ArmedVillagerRenderer.fits(npc, disguise);
        ModelPart brim = brimToHide(disguise, fighting);
        try {
            if (brim != null) {
                brim.skipDraw = true;
            }
            if (fighting) {
                armed.render(npc, (Villager) disguise, yaw, partialTick, own, buffers, light);
            } else {
                entityRenderDispatcher.getRenderer(disguise).render(disguise, yaw, partialTick, own, buffers, light);
            }
            return true;
        } catch (RuntimeException e) {
            TalkboxClient.state().disguises().failed(disguise, e);
            return false;
        } finally {
            if (brim != null) {
                brim.skipDraw = false;
            }
        }
    }

    private ModelPart brimToHide(Entity disguise, boolean fighting) {
        VillagerDress dress = TalkboxClient.state().disguises().dressOf(disguise);
        EntityRenderer<?> drawer = entityRenderDispatcher.getRenderer(disguise);
        VillagerModel<?> model = fighting ? armed.getModel() : drawer instanceof VillagerRenderer renderer ? renderer.getModel() : null;
        if (dress != null && model != null && TalkboxClient.state().disguises().pieces(dress).brimless()) {
            return model.root().getChild("head").getChild("hat").getChild("hat_rim");
        }
        return null;
    }

    @Override
    public ResourceLocation getTextureLocation(TalkboxNpcEntity entity) {
        return entity == null ? NpcSkinCache.defaultSkin(false).texture() : wide.getTextureLocation(entity);
    }
}
