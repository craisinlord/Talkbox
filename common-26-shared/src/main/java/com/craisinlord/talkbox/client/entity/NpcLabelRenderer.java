package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.client.render.LabelAlpha;
import com.craisinlord.talkbox.client.render.UiColors;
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
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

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

    private static final FormattedCharSequence QUEST = marker("!");
    private static final FormattedCharSequence TURN_IN = marker("?");
    private static final FormattedCharSequence DIALOGUE = marker("\u2026");
    private static final FormattedCharSequence BLANK = FormattedCharSequence.EMPTY;

    private final Map<String, FormattedCharSequence> parsed = new HashMap<>();
    private final Font font;

    public NpcLabelRenderer(Font font) {
        this.font = font;
    }

    public void extract(TalkboxNpcEntity npc, NpcRenderState state, double distanceSquared, float partialTick) {
        state.labelsInRange = distanceSquared <= MAX_DISTANCE_SQR && !hidden();
        if (!state.labelsInRange) {
            state.labelName = null;
            state.labelTitle = null;
            state.marker = MarkerKind.NONE;
            return;
        }
        boolean plate = showsPlate(npc);
        state.labelName = plate ? text(npc.displayNameRaw(), npc::displayNameComponent) : null;
        state.labelTitle = plate ? text(npc.titleRaw(), npc::titleComponent) : null;
        state.marker = markerFor(npc);
        state.markerBob = (float) Math.sin((npc.tickCount + partialTick) * MARKER_BOB_SPEED) * MARKER_BOB_PIXELS;
    }

    public void submit(NpcRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.labelsInRange) {
            return;
        }
        FormattedCharSequence name = state.labelName;
        FormattedCharSequence title = state.labelTitle;
        MarkerKind marker = state.marker;
        if (name == null && title == null && marker == MarkerKind.NONE) {
            return;
        }
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(0.0, state.labelHeight + LABEL_OFFSET, 0.0);
        PoseRotations.rotate(pose, camera.orientation);
        pose.scale(LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);
        float cursor = 0f;
        if (title != null) {
            pose.pushPose();
            pose.scale(TITLE_SCALE, TITLE_SCALE, 1f);
            drawText(collector, title, pose, light, 0f, UiColors.LABEL_TITLE);
            pose.popPose();
            cursor -= font.lineHeight + 1;
        }
        if (name != null) {
            drawText(collector, name, pose, light, cursor, UiColors.WHITE);
            cursor -= font.lineHeight;
        }
        drawMarker(collector, marker, state.markerBob, pose, light, cursor - MARKER_GAP);
        pose.popPose();
    }

    private static boolean hidden() {
        return McScreens.hudHidden() || TalkboxClient.ready() && TalkboxClient.state().controller().hidesNameplates();
    }

    private static boolean showsPlate(TalkboxNpcEntity npc) {
        return !TalkboxClient.ready() || TalkboxClient.state().controller().showsNameplate(npc.getId());
    }

    private static MarkerKind markerFor(TalkboxNpcEntity npc) {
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

    private void drawText(SubmitNodeCollector collector, FormattedCharSequence text, PoseStack pose, int light, float y,
            int color) {
        float x = -font.width(text) / 2f;
        float opacity = Minecraft.getInstance().options.getBackgroundOpacity(BACKGROUND_OPACITY);
        int background = UiColors.backgroundAlpha(opacity);
        int seeThroughColor = UiColors.fade(color, LabelAlpha.seeThrough(opacity));
        collector.submitText(pose, x, y, text, false, Font.DisplayMode.SEE_THROUGH, light, seeThroughColor, background,
                UiColors.TRANSPARENT);
        collector.submitText(pose, x, y, text, false, Font.DisplayMode.NORMAL, light, color, UiColors.TRANSPARENT,
                UiColors.TRANSPARENT);
    }

    private void drawMarker(SubmitNodeCollector collector, MarkerKind kind, float bob, PoseStack pose, int light,
            float bottom) {
        FormattedCharSequence glyph = glyphFor(kind);
        if (glyph == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0f, bottom - bob, 0f);
        pose.scale(MARKER_SCALE, MARKER_SCALE, 1f);
        float x = -font.width(glyph) / 2f;
        float y = -font.lineHeight;
        collector.submitText(pose, x, y, glyph, false, Font.DisplayMode.NORMAL, light, colorFor(kind),
                UiColors.TRANSPARENT, UiColors.MARKER_OUTLINE);
        pose.popPose();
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
