package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSinks;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import dev.tysontheember.embersatlas.client.AtlasClient;
import dev.tysontheember.embersatlas.marker.Marker;
import dev.tysontheember.embersatlas.marker.MarkerStore;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

final class AtlasWaypoints implements WaypointSink {
    static final String GROUP = "Talkbox";
    private static final int RGB_MASK = 0xFFFFFF;

    private AtlasWaypoints() {}

    static void register() {
        WaypointSinks.GLOBAL.register(new AtlasWaypoints());
    }

    @Override
    public void update(List<QuestWaypointsMessage.Waypoint> waypoints) {
        List<QuestWaypointsMessage.Waypoint> copy = List.copyOf(waypoints);
        Minecraft.getInstance().execute(() -> apply(copy));
    }

    private static void apply(List<QuestWaypointsMessage.Waypoint> waypoints) {
        MarkerStore store = AtlasClient.markers();
        if (store == null) {
            return;
        }
        boolean changed = false;
        for (Marker marker : List.copyOf(store.all())) {
            if (GROUP.equals(marker.group)) {
                changed |= store.remove(marker.id);
            }
        }
        ClientLevel level = Minecraft.getInstance().level;
        for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
            String dimension = waypoint.dimension() != null ? waypoint.dimension().toString()
                    : level == null ? null : level.dimension().identifier().toString();
            if (dimension == null) {
                continue;
            }
            Marker marker = new Marker();
            marker.id = UUID.nameUUIDFromBytes(("talkbox:" + waypoint.quest() + "/" + waypoint.objective() + "/" + waypoint.label())
                    .getBytes(StandardCharsets.UTF_8));
            marker.dimension = dimension;
            marker.x = Mth.floor(waypoint.x());
            marker.y = Mth.floor(waypoint.y());
            marker.z = Mth.floor(waypoint.z());
            marker.name = waypoint.label();
            marker.color = UiColors.WAYPOINT & RGB_MASK;
            marker.group = GROUP;
            marker.waypoint = Boolean.TRUE;
            marker.created = System.currentTimeMillis();
            marker.repair();
            store.add(marker);
            changed = true;
        }
        if (changed) {
            store.changed();
            store.saveIfDirty();
        }
    }
}
