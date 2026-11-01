package com.craisinlord.talkbox.compat.journeymap;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import java.util.List;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

final class JourneyMapWaypoints implements WaypointSink {
    private static final int RGB_MASK = 0xFFFFFF;

    private final IClientAPI api;

    JourneyMapWaypoints(IClientAPI api) {
        this.api = api;
    }

    @Override
    public void update(List<QuestWaypointsMessage.Waypoint> waypoints) {
        List<QuestWaypointsMessage.Waypoint> copy = List.copyOf(waypoints);
        Minecraft.getInstance().execute(() -> apply(copy));
    }

    private void apply(List<QuestWaypointsMessage.Waypoint> waypoints) {
        api.removeAllWaypoints(TalkboxJourneyMapPlugin.MOD_ID);
        ClientLevel level = Minecraft.getInstance().level;
        for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
            ResourceKey<Level> dimension = waypoint.dimension() != null
                    ? ResourceKey.create(Registries.DIMENSION, McIds.toMc(waypoint.dimension()))
                    : level == null ? null : level.dimension();
            if (dimension == null) {
                continue;
            }
            Waypoint marker = WaypointFactory.createWaypoint(TalkboxJourneyMapPlugin.MOD_ID,
                    BlockPos.containing(waypoint.x(), waypoint.y(), waypoint.z()), waypoint.label(), dimension, false);
            marker.setColor(UiColors.WAYPOINT & RGB_MASK);
            api.addWaypoint(TalkboxJourneyMapPlugin.MOD_ID, marker);
        }
    }
}
