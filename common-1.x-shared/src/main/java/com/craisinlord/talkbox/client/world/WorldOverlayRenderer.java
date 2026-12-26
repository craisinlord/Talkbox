package com.craisinlord.talkbox.client.world;

import com.craisinlord.talkbox.client.entity.NpcLabelRenderer;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.client.render.WorldQuads;
import com.craisinlord.talkbox.client.screen.TradeScreen;
import com.craisinlord.talkbox.core.bark.client.BarkFrame;
import com.craisinlord.talkbox.core.bark.client.ClientBarkModel;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.marker.HeadLayout;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.emote.client.ClientEmoteModel;
import com.craisinlord.talkbox.core.emote.client.ClientEmoteModel.EmoteFrame;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.craisinlord.talkbox.client.platform.McIds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class WorldOverlayRenderer {
    public static final float BASE_SCALE = HeadLayout.OVERLAY_SCALE;
    public static final double MAX_DISTANCE = 48.0;
    public static final float BUBBLE_Z = -WorldFacing.SIGN;
    public static final float EMOTE_SCALE = 1.6f;
    public static final float EMOTE_PADDING = 3f;
    public static final float EMOTE_BUBBLE_OPACITY = 0.85f;
    public static final float EMOTE_MIN_ALPHA = 0.02f;
    public static final double EMOTE_GAP = HeadLayout.EMOTE_GAP;
    private static final int MAX_EMOTE_GLYPHS = 64;
    public static final double WAYPOINT_MAX_RENDER = HeadLayout.WAYPOINT_MAX_RENDER;
    public static final double WAYPOINT_MIN_DISTANCE = 2.0;
    public static final double WAYPOINT_LIFT = 1.2;
    public static final float WAYPOINT_SCALE = HeadLayout.WAYPOINT_SCALE;
    private static final String WAYPOINT_GLYPH = "\u25C6";

    private final TalkboxClientController controller;
    private final GlyphMetrics metrics;
    private final DrawListRenderer drawListRenderer;
    private final LongSupplier clock;
    private final DrawList drawList = new DrawList();
    private final Map<String, FormattedCharSequence> emoteGlyphs = new HashMap<>();
    private PoseStack pose = new PoseStack();

    public WorldOverlayRenderer(TalkboxClientController controller, GlyphMetrics metrics, DrawListRenderer drawListRenderer,
            LongSupplier clock) {
        this.controller = controller;
        this.metrics = metrics;
        this.drawListRenderer = drawListRenderer;
        this.clock = clock;
    }

    public void render(PoseStack viewPose, float partialTick) {
        pose = viewPose;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }
        if (controller.markers().entityMarkers().isEmpty() && controller.markers().blockMarkers().isEmpty()
                && controller.barks().activeCount() == 0 && controller.emotes().activeCount() == 0
                && controller.waypoints().all().isEmpty()) {
            return;
        }
        Camera camera = minecraft.gameRenderer.getMainCamera();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Font font = minecraft.font;
        renderMarkers(level, camera, buffers, font, partialTick);
        renderBarks(level, camera, buffers, partialTick);
        renderEmotes(level, camera, buffers, font, partialTick);
        renderWaypoints(level, camera, buffers, font, partialTick);
        // flushes the shared buffer early, iris/oculus might not like it. own buffer source if ppl report it
        buffers.endBatch();
    }

    private void renderMarkers(ClientLevel level, Camera camera, MultiBufferSource buffers, Font font, float partialTick) {
        if (!Minecraft.renderNames() || controller.hidesNameplates()) {
            return;
        }
        float bob = (float) Math.sin((level.getGameTime() + partialTick) * NpcLabelRenderer.MARKER_BOB_SPEED)
                * NpcLabelRenderer.MARKER_BOB_PIXELS;
        for (Map.Entry<Integer, MarkerKind> entry : controller.markers().entityMarkers().entrySet()) {
            Entity entity = level.getEntity(entry.getKey());
            if (entity == null || entity instanceof TalkboxNpcEntity) {
                continue;
            }
            marker(camera, buffers, font, WorldAnchors.markerAnchor(entity, partialTick), entry.getValue(), bob);
        }
        for (Map.Entry<String, MarkerKind> entry : controller.markers().blockMarkers().entrySet()) {
            WorldAnchors.blockTop(level, entry.getKey())
                    .ifPresent(anchor -> marker(camera, buffers, font, anchor, entry.getValue(), bob));
        }
    }

    private void marker(Camera camera, MultiBufferSource buffers, Font font, Vec3 anchor, MarkerKind kind, float bob) {
        FormattedCharSequence glyph = NpcLabelRenderer.glyphFor(kind);
        if (glyph == null || !begin(camera, anchor, 1f)) {
            return;
        }
        pose.translate(0f, -bob, 0f);
        pose.scale(NpcLabelRenderer.MARKER_SCALE, NpcLabelRenderer.MARKER_SCALE, 1f);
        font.drawInBatch8xOutline(glyph, -font.width(glyph) / 2f, -font.lineHeight, NpcLabelRenderer.colorFor(kind),
                UiColors.MARKER_OUTLINE, pose.last().pose(), buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private void renderBarks(ClientLevel level, Camera camera, MultiBufferSource buffers, float partialTick) {
        ClientBarkModel barks = controller.barks();
        if (!barks.showBarks() || barks.activeCount() == 0 || Minecraft.getInstance().screen instanceof TradeScreen) {
            return;
        }
        long now = clock.getAsLong();
        for (NpcHandle npc : barks.activeNpcs()) {
            Optional<BarkFrame> frame = barks.frame(npc, now, metrics);
            Optional<Vec3> anchor = WorldAnchors.head(level, npc, partialTick);
            if (frame.isEmpty() || anchor.isEmpty()) {
                continue;
            }
            Vec3 position = anchor.get();
            position = position.add(0.0, overlayBase(level, npc, position.distanceTo(camera.getPosition())), 0.0);
            bubble(camera, buffers, frame.get(), position);
        }
    }

    private void renderEmotes(ClientLevel level, Camera camera, MultiBufferSource buffers, Font font, float partialTick) {
        ClientEmoteModel emotes = controller.emotes();
        if (emotes.activeCount() == 0) {
            return;
        }
        boolean talking = controller.hidesNameplates();
        long now = clock.getAsLong();
        ThemeDefinition theme = emoteTheme();
        for (NpcHandle npc : emotes.activeNpcs()) {
            Optional<EmoteFrame> frame = emotes.frame(npc, now);
            Optional<Vec3> anchor = talking ? WorldAnchors.talkingHead(level, npc, partialTick)
                    : WorldAnchors.head(level, npc, partialTick);
            if (frame.isEmpty() || anchor.isEmpty()) {
                continue;
            }
            Vec3 position = anchor.get();
            if (!talking) {
                position = position.add(0.0, overlayBase(level, npc, position.distanceTo(camera.getPosition())), 0.0);
            }
            position = position.add(0.0, barkLift(npc, now, position, camera.getPosition()), 0.0);
            emote(camera, buffers, font, theme, frame.get(), position);
        }
    }

    private void emote(Camera camera, MultiBufferSource buffers, Font font, ThemeDefinition theme, EmoteFrame frame, Vec3 anchor) {
        if (frame.alpha() < EMOTE_MIN_ALPHA || frame.scale() <= 0f || !begin(camera, anchor, EMOTE_SCALE * frame.scale())) {
            return;
        }
        EmoteCatalog.Picture picture = frame.style().picture();
        FormattedCharSequence glyph = picture == null ? emoteGlyph(frame.glyph()) : FormattedCharSequence.EMPTY;
        float glyphScale = frame.style().glyphScale();
        float contentWidth = picture == null ? font.width(glyph) * glyphScale : picture.width();
        float bubblePadding = theme.contentPadding(EMOTE_PADDING);
        float padding = frame.style().bubble() ? bubblePadding : 0f;
        float width = contentWidth + padding * 2f;
        float height = frame.height(bubblePadding);
        int light = LightTexture.FULL_BRIGHT;
        pose.translate(0f, -frame.rise(), 0f);
        if (frame.style().bubble()) {
            WorldQuads.panel(pose.last().pose(), buffers, theme.box(), -width / 2f, -height, width, height, BUBBLE_Z,
                    UiColors.fade(UiColors.WHITE, EMOTE_BUBBLE_OPACITY * frame.alpha()), light);
        }
        if (picture != null) {
            WorldQuads.picture(pose.last().pose(), buffers, picture.texture(), -contentWidth / 2f, -height + padding, contentWidth, picture.height(),
                    frame.pictureFrame() / (float) picture.frames(), (frame.pictureFrame() + 1) / (float) picture.frames(),
                    UiColors.fade(UiColors.WHITE, frame.alpha()), light);
            pose.popPose();
            return;
        }
        pose.translate(-contentWidth / 2f, -height + padding + glyphScale, 0f);
        pose.scale(glyphScale, glyphScale, 1f);
        font.drawInBatch8xOutline(glyph, 0f, 0f, UiColors.fade(frame.color(), frame.alpha()),
                UiColors.fade(UiColors.MARKER_OUTLINE, frame.alpha()), pose.last().pose(), buffers, light);
        pose.popPose();
    }

    private void renderWaypoints(ClientLevel level, Camera camera, MultiBufferSource buffers, Font font, float partialTick) {
        if (!Minecraft.renderNames() || controller.hidesNameplates()) {
            return;
        }
        List<QuestWaypointsMessage.Waypoint> waypoints = controller.waypoints().inDimension(McIds.dimension(level));
        Vec3 cam = camera.getPosition();
        Map<String, Integer> stacked = new HashMap<>();
        for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
            Optional<Vec3> plate = WorldAnchors.plate(level, waypoint.handle(), partialTick);
            Vec3 target = plate.orElseGet(() -> new Vec3(waypoint.x(), waypoint.y() + WAYPOINT_LIFT, waypoint.z()));
            double distance = target.distanceTo(cam);
            if (distance < WAYPOINT_MIN_DISTANCE) {
                continue;
            }
            Vec3 anchor = distance > WAYPOINT_MAX_RENDER ? cam.add(target.subtract(cam).normalize().scale(WAYPOINT_MAX_RENDER)) : target;
            if (!begin(camera, anchor, WAYPOINT_SCALE)) {
                continue;
            }
            if (plate.isPresent()) {
                int below = stacked.merge(waypoint.handle().handle(), 1, Integer::sum) - 1;
                pose.translate(0.0, -HeadLayout.waypointRise(headOf(level, waypoint.handle(), distance), below), 0.0);
            }
            String label = waypoint.label() + " (" + Math.round(distance) + "m)";
            int light = LightTexture.FULL_BRIGHT;
            float half = font.width(label) / 2f;
            WorldQuads.fillSeeThrough(pose.last().pose(), buffers, -half - 1f, -font.lineHeight - 1f, half + 1f, 0f, 0f,
                    UiColors.SCREEN_SHADE, light);
            waypointText(buffers, font, WAYPOINT_GLYPH, -font.lineHeight * 2f, UiColors.WAYPOINT, light);
            waypointText(buffers, font, label, -font.lineHeight, UiColors.WAYPOINT_LABEL, light);
            pose.popPose();
        }
    }

    private void waypointText(MultiBufferSource buffers, Font font, String text, float y, int color, int light) {
        float x = -font.width(text) / 2f;
        font.drawInBatch(text, x, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, UiColors.TRANSPARENT,
                light);
        font.drawInBatch(text, x, y, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, UiColors.TRANSPARENT, light);
    }

    private ThemeDefinition emoteTheme() {
        return controller.content().theme(controller.serverSettings().defaultTheme(), null);
    }

    private HeadLayout.Head headOf(ClientLevel level, NpcHandle npc, double distance) {
        long now = clock.getAsLong();
        ClientBarkModel barks = controller.barks();
        double bark = barks.showBarks() ? barks.frame(npc, now, metrics).map(frame -> frame.bubbleHeight() * frame.scale()).orElse(0f) : 0.0;
        double emote = controller.emotes().frame(npc, now)
                .map(frame -> (frame.height(emoteTheme().contentPadding(EMOTE_PADDING)) + frame.rise()) * EMOTE_SCALE * frame.scale()).orElse(0f);
        return head(level, npc, bark, emote, distance);
    }

    private HeadLayout.Head head(ClientLevel level, NpcHandle npc, double bark, double emote, double distance) {
        TalkboxNpcEntity talkbox = WorldAnchors.entity(level, npc) instanceof TalkboxNpcEntity found ? found : null;
        boolean marker = !controller.hidesNameplates() && (hasMarker(level, npc)
                || talkbox != null && controller.markers().markerFor(talkbox.getId(), npc.npc()) != MarkerKind.NONE);
        return new HeadLayout.Head(talkbox != null, talkbox != null && !talkbox.displayNameRaw().isEmpty(),
                talkbox != null && !talkbox.titleRaw().isEmpty(), marker, bark, emote, distance);
    }

    private double overlayBase(ClientLevel level, NpcHandle npc, double distance) {
        return HeadLayout.overlayBase(head(level, npc, 0.0, 0.0, distance));
    }

    private boolean hasMarker(ClientLevel level, NpcHandle npc) {
        if (npc.kind() == NpcHandle.Kind.BLOCK) {
            return controller.markers().forBlock(npc.handle()) != MarkerKind.NONE;
        }
        return npc.networkId() >= 0 && controller.markers().forEntity(npc.networkId()) != MarkerKind.NONE;
    }

    private void bubble(Camera camera, MultiBufferSource buffers, BarkFrame frame, Vec3 anchor) {
        if (!begin(camera, anchor, frame.scale())) {
            return;
        }
        float width = frame.bubbleWidth();
        float height = frame.bubbleHeight();
        float left = -width / 2f;
        float top = -height;
        int light = LightTexture.FULL_BRIGHT;
        WorldQuads.panel(pose.last().pose(), buffers, frame.theme().box(), left, top, width, height, BUBBLE_Z,
                UiColors.fade(UiColors.WHITE, frame.backgroundOpacity()), light);
        pose.translate(left + frame.textX(), top + frame.textY(), 0f);
        frame.fill(drawList, controller.defaultFrameOptions().accessibility());
        drawListRenderer.renderWorld(drawList, pose, buffers, 1f, light, false);
        pose.popPose();
    }

    private boolean begin(Camera camera, Vec3 anchor, float extraScale) {
        Vec3 cam = camera.getPosition();
        double distance = anchor.distanceTo(cam);
        if (distance > MAX_DISTANCE) {
            return false;
        }
        float scale = BASE_SCALE * extraScale * HeadLayout.boost(distance);
        pose.pushPose();
        pose.translate(anchor.x - cam.x, anchor.y - cam.y, anchor.z - cam.z);
        pose.mulPose(camera.rotation());
        pose.scale(WorldFacing.SIGN * scale, -scale, scale);
        return true;
    }

    private FormattedCharSequence emoteGlyph(String glyph) {
        if (emoteGlyphs.size() > MAX_EMOTE_GLYPHS) {
            emoteGlyphs.clear();
        }
        return emoteGlyphs.computeIfAbsent(glyph,
                text -> Component.literal(text).withStyle(Style.EMPTY.withBold(true)).getVisualOrderText());
    }

    private double barkLift(NpcHandle npc, long now, Vec3 anchor, Vec3 cam) {
        ClientBarkModel barks = controller.barks();
        if (!barks.showBarks() || barks.activeCount() == 0) {
            return 0.0;
        }
        Optional<BarkFrame> frame = barks.frame(npc, now, metrics);
        if (frame.isEmpty()) {
            return 0.0;
        }
        return frame.get().bubbleHeight() * BASE_SCALE * frame.get().scale() * HeadLayout.boost(anchor.distanceTo(cam)) + EMOTE_GAP;
    }
}
