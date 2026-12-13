package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.TexturedQuadBatch;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.present.layout.PortraitLook;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.client.Minecraft;
import com.craisinlord.talkbox.client.render.TbGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class PortraitRenderer {
    public static final int INNER_INSET = 3;
    public static final float VISIBLE_BLOCKS = 0.9f;
    public static final float EYE_FRACTION = 0.45f;
    public static final float ENTITY_Y_OFFSET = 0.0625f;
    private static final int SKIN_SIZE = 64;
    private static final int FACE_U = 8;
    private static final int HAT_U = 40;
    private static final int FACE_V = 8;
    private static final int FACE_SIZE = 8;

    private final ThemeRenderer themeRenderer;
    private final TexturedQuadBatch batch = new TexturedQuadBatch();

    public PortraitRenderer(ThemeRenderer themeRenderer) {
        this.themeRenderer = themeRenderer;
    }

    public void render(TbGraphics graphics, ThemeDefinition theme, PortraitSpec spec, int x, int y, int size,
            int mouseX, int mouseY, float alpha) {
        themeRenderer.boxBehind(graphics, theme, x, y, size, size, alpha);
        int inset = Math.min(size / 4, Math.max(INNER_INSET, theme.box().opening()));
        int ix = x + inset;
        int iy = y + inset;
        int inner = size - inset * 2;
        picture(graphics, spec, ix, iy, inner, mouseX, mouseY, alpha);
        themeRenderer.boxInFront(graphics, theme, x, y, size, size, alpha);
    }

    private void picture(TbGraphics graphics, PortraitSpec spec, int ix, int iy, int inner, int mouseX, int mouseY, float alpha) {
        if (spec.kind() == PortraitSpec.Kind.TEXTURE && spec.texture() != null) {
            batch.begin(graphics, McIds.toMc(spec.texture()), inner, inner, UiColors.fade(UiColors.WHITE, alpha));
            batch.quad(ix, iy, ix + inner, iy + inner, 0, 0, inner, inner);
            batch.end();
            return;
        }
        Entity entity = entity(spec.entityId());
        Identifier skin = spec.kind() == PortraitSpec.Kind.FACE || asleep(entity) ? skin(entity) : null;
        if (skin != null) {
            batch.begin(graphics, skin, SKIN_SIZE, SKIN_SIZE, UiColors.fade(UiColors.WHITE, alpha));
            batch.quad(ix, iy, ix + inner, iy + inner, FACE_U, FACE_V, FACE_U + FACE_SIZE, FACE_V + FACE_SIZE);
            batch.quad(ix, iy, ix + inner, iy + inner, HAT_U, FACE_V, HAT_U + FACE_SIZE, FACE_V + FACE_SIZE);
            batch.end();
        } else if (entity instanceof LivingEntity living && alpha > 0.5f) {
            renderEntity(graphics, living, ix, iy, inner, mouseX, mouseY);
        }
    }

    private static boolean asleep(Entity entity) {
        return entity instanceof TalkboxNpcEntity npc && TalkboxNpcEntity.POSE_SLEEP.equals(npc.effectivePose());
    }

    private static Entity entity(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (id == PortraitSpec.LOCAL_PLAYER) {
            return minecraft.player;
        }
        return minecraft.level == null ? null : minecraft.level.getEntity(id);
    }

    private static Identifier skin(Entity entity) {
        if (entity instanceof AbstractClientPlayer player) {
            return player.getSkin().body().texturePath();
        }
        if (entity instanceof TalkboxNpcEntity npc && npc.disguiseType().isEmpty() && TalkboxClient.state().models().modelOf(npc) == null) {
            return TalkboxClient.state().skins().resolve(npc.skin(), npc.slimArms()).texture();
        }
        return null;
    }

    private static void renderEntity(TbGraphics graphics, LivingEntity living, int x, int y, int size, int mouseX,
            int mouseY) {
        int scale = Math.max(1, Math.round(size / VISIBLE_BLOCKS));
        float eyeAboveCenter = TalkboxClient.state().models().eyeHeight(living) - living.getBbHeight() / 2f;
        float drawnScale = living instanceof TalkboxNpcEntity ? 1f : living.getScale();
        float centerY = y + size * EYE_FRACTION + eyeAboveCenter * scale / drawnScale;
        boolean low = centerY >= y + size / 2f;
        int top = low ? y : Math.round(centerY * 2f - y - size);
        int bottom = low ? Math.round(centerY * 2f - y) : y + size;
        float centerX = x + size / 2f;
        float lookX = centerX - PortraitLook.offset(centerX - mouseX);
        float lookY = centerY - PortraitLook.offset(centerY - mouseY);
        graphics.scissor(x, y, x + size, y + size);
        LivingEntityRenderState renderState = (LivingEntityRenderState) Minecraft.getInstance()
                .getEntityRenderDispatcher().extractEntity(living, graphics.source().partialTicks());
        renderState.yRot = (lookX - centerX) * 0.4f;
        renderState.xRot = (lookY - centerY) * 0.4f;
        graphics.source().entity(renderState, scale, new org.joml.Vector3f(0f, ENTITY_Y_OFFSET, 0f),
                new org.joml.Quaternionf(), new org.joml.Quaternionf(), x, top, x + size, bottom);
        graphics.endScissor();
    }
}
