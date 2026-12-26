package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSinks;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import dev.tysontheember.embersatlas.client.AtlasClient;
import dev.tysontheember.embersatlas.marker.Marker;
import dev.tysontheember.embersatlas.marker.MarkerStore;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        Map<UUID, Marker> next = new LinkedHashMap<>();
        ClientLevel level = Minecraft.getInstance().level;
        for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
            String dimension = waypoint.dimension() != null ? waypoint.dimension().toString()
                    : level == null ? null : level.dimension().identifier().toString();
            if (dimension == null) {
                continue;
            }
            Marker marker = new Marker();
            marker.id = UUID.nameUUIDFromBytes(("talkbox:" + waypoint.quest() + "/" + waypoint.objective()).getBytes(StandardCharsets.UTF_8));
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
            next.put(marker.id, marker);
        }
        for (Marker shown : List.copyOf(store.all())) {
            if (!GROUP.equals(shown.group)) {
                continue;
            }
            Marker update = next.remove(shown.id);
            if (update == null) {
                store.remove(shown.id);
            } else {
                move(shown, update);
            }
        }
        next.values().forEach(store::add);
        store.saveIfDirty();
    }

    private static void move(Marker shown, Marker update) {
        shown.dimension = update.dimension;
        shown.x = update.x;
        shown.y = update.y;
        shown.z = update.z;
        shown.name = update.name;
    }
}
