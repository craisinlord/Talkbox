package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.client.world.WorldFacing;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.marker.HeadLayout;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

public final class NpcLabelRenderer {
    public static final double MAX_DISTANCE_SQR = 64.0 * 64.0;
    public static final float LABEL_SCALE = HeadLayout.LABEL_SCALE;
    public static final float TITLE_SCALE = 0.75f;
    public static final float MARKER_SCALE = HeadLayout.MARKER_SCALE;
    public static final float LABEL_OFFSET = HeadLayout.LABEL_OFFSET;
    public static final float MARKER_GAP = HeadLayout.MARKER_GAP;
    public static final float MARKER_BOB_PIXELS = HeadLayout.MARKER_BOB_PIXELS;
    public static final float MARKER_BOB_SPEED = 0.12f;
    public static final float BACKGROUND_OPACITY = 0.25f;
    private static final int MAX_CACHED_TEXTS = 256;

    private static final FormattedCharSequence QUEST = marker(symbolFor(MarkerKind.QUEST_AVAILABLE));
    private static final FormattedCharSequence TURN_IN = marker(symbolFor(MarkerKind.TURN_IN));
    private static final FormattedCharSequence DIALOGUE = marker(symbolFor(MarkerKind.NEW_DIALOGUE));
    private static final FormattedCharSequence BLANK = FormattedCharSequence.EMPTY;

    private final Map<String, FormattedCharSequence> parsed = new HashMap<>();
    private final EntityRenderDispatcher dispatcher;
    private final Font font;

    public NpcLabelRenderer(EntityRenderDispatcher dispatcher, Font font) {
        this.dispatcher = dispatcher;
        this.font = font;
    }

    public void render(TalkboxNpcEntity npc, float height, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light) {
        if (dispatcher.distanceToSqr(npc) > MAX_DISTANCE_SQR || hidden()) {
            return;
        }
        boolean plate = showsPlate(npc);
        FormattedCharSequence name = plate ? text(npc.displayNameRaw(), npc::displayNameComponent) : null;
        FormattedCharSequence title = plate ? text(npc.titleRaw(), npc::titleComponent) : null;
        MarkerKind marker = markerFor(npc);
        if (name == null && title == null && marker == MarkerKind.NONE) {
            return;
        }
        pose.pushPose();
        pose.translate(0.0, height + LABEL_OFFSET, 0.0);
        pose.mulPose(dispatcher.cameraOrientation());
        pose.scale(WorldFacing.SIGN * LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);
        float cursor = 0f;
        if (title != null) {
            pose.pushPose();
            pose.scale(TITLE_SCALE, TITLE_SCALE, 1f);
            drawText(title, pose.last().pose(), buffers, light, 0f, UiColors.LABEL_TITLE,
                    UiColors.LABEL_TITLE_SEE_THROUGH);
            pose.popPose();
            cursor -= font.lineHeight + 1;
        }
        if (name != null) {
            drawText(name, pose.last().pose(), buffers, light, cursor, UiColors.WHITE, UiColors.LABEL_SEE_THROUGH);
            cursor -= font.lineHeight;
        }
        drawMarker(npc, marker, partialTick, pose, buffers, light, cursor - MARKER_GAP);
        pose.popPose();
    }

    private static boolean hidden() {
        return !Minecraft.renderNames() || TalkboxClient.ready() && TalkboxClient.state().controller().hidesNameplates();
    }

    public static boolean showsPlate(TalkboxNpcEntity npc) {
        return !TalkboxClient.ready() || TalkboxClient.state().controller().showsNameplate(npc.getId());
    }

    public static MarkerKind markerFor(TalkboxNpcEntity npc) {
        if (!TalkboxClient.ready()) {
            return MarkerKind.NONE;
        }
        TbId id = McIds.parseId(npc.npcId());
        return TalkboxClient.state().controller().markers().markerFor(npc.getId(), id);
    }

    private FormattedCharSequence text(String raw, Supplier<Component> parser) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        if (parsed.size() > MAX_CACHED_TEXTS) {
            parsed.clear();
        }
        FormattedCharSequence cached = parsed.get(raw);
        if (cached == null) {
            Component component = parser.get();
            cached = component == null || component.getString().isEmpty() ? BLANK : component.getVisualOrderText();
            parsed.put(raw, cached);
        }
        return cached == BLANK ? null : cached;
    }

    private void drawText(FormattedCharSequence text, Matrix4f matrix, MultiBufferSource buffers, int light, float y,
            int color, int seeThroughColor) {
        float x = -font.width(text) / 2f;
        int background = UiColors.backgroundAlpha(
                Minecraft.getInstance().options.getBackgroundOpacity(BACKGROUND_OPACITY));
        font.drawInBatch(text, x, y, seeThroughColor, false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, background,
                light);
        font.drawInBatch(text, x, y, color, false, matrix, buffers, Font.DisplayMode.NORMAL, 0, light);
    }

    private void drawMarker(TalkboxNpcEntity npc, MarkerKind kind, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, float bottom) {
        FormattedCharSequence glyph = glyphFor(kind);
        if (glyph == null) {
            return;
        }
        float bob = (float) Math.sin((npc.tickCount + partialTick) * MARKER_BOB_SPEED) * MARKER_BOB_PIXELS;
        pose.pushPose();
        pose.translate(0f, bottom - bob, 0f);
        pose.scale(MARKER_SCALE, MARKER_SCALE, 1f);
        float x = -font.width(glyph) / 2f;
        float y = -font.lineHeight;
        font.drawInBatch8xOutline(glyph, x, y, colorFor(kind), UiColors.MARKER_OUTLINE, pose.last().pose(), buffers,
                light);
        pose.popPose();
    }

    public static String symbolFor(MarkerKind kind) {
        return switch (kind) {
            case QUEST_AVAILABLE -> "!";
            case TURN_IN -> "?";
            case NEW_DIALOGUE -> "…";
            default -> null;
        };
    }

    public static FormattedCharSequence glyphFor(MarkerKind kind) {
        return switch (kind) {
            case QUEST_AVAILABLE -> QUEST;
            case TURN_IN -> TURN_IN;
            case NEW_DIALOGUE -> DIALOGUE;
            default -> null;
        };
    }

    public static int colorFor(MarkerKind kind) {
        return switch (kind) {
            case QUEST_AVAILABLE -> UiColors.MARKER_QUEST;
            case TURN_IN -> UiColors.MARKER_TURN_IN;
            default -> UiColors.MARKER_DIALOGUE;
        };
    }

    private static FormattedCharSequence marker(String text) {
        return Component.literal(text).withStyle(Style.EMPTY.withBold(true)).getVisualOrderText();
    }
}
