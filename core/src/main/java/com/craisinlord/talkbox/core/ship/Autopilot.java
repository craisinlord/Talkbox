package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.sequence.Vec3;

public final class Autopilot {
    public static final double TICK = 0.05;
    public static final double ARRIVAL_RADIUS = 3.0;
    public static final double ARRIVAL_HEIGHT = 1.5;
    public static final double ARRIVAL_SPEED = 1.5;
    private static final double BRAKING = 2.5;
    private static final double CLIMB = 4.0;
    private static final double RESPONSE = 0.4;
    private static final double INTEGRAL_TIME = 1.2;
    private static final double MAX_ACCEL = 30;
    private static final double MAX_INTEGRAL = 20;
    private static final double CRUISE_RANGE = 24;
    private static final double TURN_RANGE = 6;
    private static final double FULL_TURN = Math.PI / 4;
    private static final double TURNING_THROTTLE = 0.35;

    public record State(Vec3 pos, Vec3 velocity, Vec3 forward) {}

    public record Command(Vec3 accel, double throttle, double steer, double yawError, boolean arrived) {}

    private final PilotOrder order;
    private Vec3 target;
    private Vec3 integral = Vec3.ZERO;
    private boolean arrived;
    private double cap = Double.POSITIVE_INFINITY;

    public Autopilot(PilotOrder order, Vec3 target) {
        this.order = order;
        this.target = target;
    }

    public PilotOrder order() {
        return order;
    }

    public Vec3 target() {
        return target;
    }

    public void retarget(Vec3 to) {
        target = to;
        arrived = false;
    }

    public void cap(double speed) {
        cap = speed > 0 ? speed : Double.POSITIVE_INFINITY;
    }

    public boolean arrived() {
        return arrived;
    }

    public Command step(State state) {
        Vec3 desired = desiredVelocity(state.pos());
        Vec3 error = desired.subtract(state.velocity());
        integral = clamp(integral.add(error.scale(TICK / INTEGRAL_TIME)), MAX_INTEGRAL);
        Vec3 accel = clamp(error.scale(1 / RESPONSE).add(integral), MAX_ACCEL);
        Vec3 offset = target.subtract(state.pos());
        double flat = Math.hypot(offset.x(), offset.z());
        if (!arrived && flat <= ARRIVAL_RADIUS && Math.abs(offset.y()) <= ARRIVAL_HEIGHT && state.velocity().length() <= ARRIVAL_SPEED) {
            arrived = true;
        }
        double yawError = 0;
        double steer = 0;
        if (state.forward() != null && flat > TURN_RANGE) {
            yawError = yawError(state.forward(), offset);
            steer = Math.max(-1, Math.min(1, yawError / FULL_TURN));
        }
        double horizontal = Math.hypot(desired.x(), desired.z());
        double alignment = state.forward() == null ? 1 : TURNING_THROTTLE + (1 - TURNING_THROTTLE) * Math.max(0, Math.cos(yawError));
        double throttle = Math.max(0, Math.min(1, horizontal / order.speed() * alignment));
        return new Command(accel, throttle, steer, yawError, arrived);
    }

    Vec3 desiredVelocity(Vec3 pos) {
        Vec3 offset = target.subtract(pos);
        double flat = Math.hypot(offset.x(), offset.z());
        double cruiseY = target.y();
        if (order.hasAltitude() && flat > CRUISE_RANGE) {
            cruiseY = order.altitude();
        } else if (order.hasAltitude() && !order.land()) {
            cruiseY = Math.max(target.y(), Math.min(order.altitude(), target.y() + flat));
        }
        double speed = Math.min(Math.min(order.speed(), cap), Math.sqrt(2 * BRAKING * flat));
        double vx = flat < 1.0E-6 ? 0 : offset.x() / flat * speed;
        double vz = flat < 1.0E-6 ? 0 : offset.z() / flat * speed;
        double climb = order.land() && flat < ARRIVAL_RADIUS ? CLIMB / 2 : CLIMB;
        double vy = Math.max(-climb, Math.min(climb, (cruiseY - pos.y()) * 0.8));
        return new Vec3(vx, vy, vz);
    }

    public static double yawError(Vec3 forward, Vec3 toward) {
        double have = Math.atan2(-forward.x(), forward.z());
        double want = Math.atan2(-toward.x(), toward.z());
        double delta = want - have;
        while (delta > Math.PI) {
            delta -= 2 * Math.PI;
        }
        while (delta < -Math.PI) {
            delta += 2 * Math.PI;
        }
        return delta;
    }

    private static Vec3 clamp(Vec3 vec, double max) {
        double length = vec.length();
        return length > max ? vec.scale(max / length) : vec;
    }
}
