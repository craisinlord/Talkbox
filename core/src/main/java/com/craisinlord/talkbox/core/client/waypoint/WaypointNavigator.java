package com.craisinlord.talkbox.core.client.waypoint;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import java.util.Locale;
import java.util.Optional;

public final class WaypointNavigator {
    public static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    public static final String OTHER_DIMENSION = "•";
    public static final double ARRIVED_DISTANCE = 4.0;
    private static final double SECTOR_DEGREES = 45.0;
    private static final int KILOMETER = 1000;

    public record Viewer(TbId dimension, double x, double y, double z, float yaw) {}

    public record Hint(String arrow, int distance, boolean sameDimension) {
        public String text() {
            if (!sameDimension) {
                return arrow;
            }
            String meters = distance >= KILOMETER ? String.format(Locale.ROOT, "%.1fkm", distance / 1000.0) : distance + "m";
            return arrow + " " + meters;
        }
    }

    private WaypointNavigator() {}

    public static Optional<Hint> hint(QuestWaypointsMessage.Waypoint waypoint, Viewer viewer) {
        if (waypoint == null || viewer == null) {
            return Optional.empty();
        }
        boolean same = waypoint.dimension() == null || viewer.dimension() == null || waypoint.dimension().equals(viewer.dimension());
        if (!same) {
            return Optional.of(new Hint(OTHER_DIMENSION, 0, false));
        }
        double dx = waypoint.x() - viewer.x();
        double dy = waypoint.y() - viewer.y();
        double dz = waypoint.z() - viewer.z();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return Optional.of(new Hint(arrow(dx, dz, viewer.yaw()), (int) Math.round(distance), true));
    }

    public static String arrow(double dx, double dz, float yaw) {
        if (dx * dx + dz * dz < ARRIVED_DISTANCE * ARRIVED_DISTANCE) {
            return ARROWS[0];
        }
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double relative = wrap(targetYaw - yaw);
        int sector = (int) Math.floor((relative + SECTOR_DEGREES / 2) / SECTOR_DEGREES);
        return ARROWS[Math.floorMod(sector, ARROWS.length)];
    }

    static double wrap(double degrees) {
        double value = degrees % 360.0;
        if (value < 0) {
            value += 360.0;
        }
        return value;
    }
}
