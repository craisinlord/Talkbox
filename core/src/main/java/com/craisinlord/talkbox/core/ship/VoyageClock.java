package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.behavior.DayTime;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.List;

public final class VoyageClock {
    public static final double TICKS_PER_SECOND = 20.0;
    private static final double CLIMB_SHARE = 0.15;

    public record State(boolean docked, int stop, int from, double progress) {
        public boolean sailing() {
            return !docked;
        }
    }

    private VoyageClock() {}

    public static State at(VoyageSpec spec, int timeOfDay) {
        List<VoyageStop> stops = spec.stops();
        int time = Math.floorMod(timeOfDay, DayTime.DAY_LENGTH);
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).window().contains(time)) {
                return new State(true, i, i, 1);
            }
        }
        for (int i = 0; i < stops.size(); i++) {
            int next = (i + 1) % stops.size();
            int start = stops.get(i).window().to();
            int length = legTicks(spec, i);
            int into = Math.floorMod(time - start, DayTime.DAY_LENGTH);
            if (length > 0 && into < length) {
                return new State(false, next, i, (double) into / length);
            }
        }
        return new State(true, 0, 0, 1);
    }

    public static int legTicks(VoyageSpec spec, int from) {
        List<VoyageStop> stops = spec.stops();
        int next = (from + 1) % stops.size();
        return Math.floorMod(stops.get(next).window().from() - stops.get(from).window().to(), DayTime.DAY_LENGTH);
    }

    public static int coveredTicks(VoyageSpec spec) {
        int total = 0;
        for (int i = 0; i < spec.stops().size(); i++) {
            total += spec.stops().get(i).window().length() + legTicks(spec, i);
        }
        return total;
    }

    public static double neededSpeed(VoyageSpec spec, int from) {
        int ticks = legTicks(spec, from);
        double distance = spec.stops().get(from).at().pos().distanceTo(spec.stops().get((from + 1) % spec.stops().size()).at().pos());
        return ticks <= 0 ? Double.POSITIVE_INFINITY : distance / (ticks / TICKS_PER_SECOND);
    }

    public static Vec3 expected(VoyageSpec spec, State state) {
        Vec3 to = spec.stops().get(state.stop()).at().pos();
        if (state.docked()) {
            return to;
        }
        Vec3 from = spec.stops().get(state.from()).at().pos();
        double progress = Math.max(0, Math.min(1, state.progress()));
        Vec3 flat = Vec3.lerp(from, to, progress);
        if (!spec.hasAltitude()) {
            return flat;
        }
        double climb = Math.min(1, Math.min(progress, 1 - progress) / CLIMB_SHARE);
        double y = flat.y() + (Math.max(flat.y(), spec.altitude()) - flat.y()) * climb;
        return new Vec3(flat.x(), y, flat.z());
    }
}
