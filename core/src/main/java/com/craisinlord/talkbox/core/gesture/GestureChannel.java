package com.craisinlord.talkbox.core.gesture;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

enum GestureChannel {
    HEAD(Kind.ANGLES, (v, out) -> {
        out.headPitch += v[0];
        out.headYaw += v[1];
        out.headRoll += v[2];
    }),
    BODY(Kind.ANGLES, (v, out) -> {
        out.bodyPitch += v[0];
        out.bodyYaw += v[1];
        out.bodyRoll += v[2];
    }),
    RIGHT_ARM(Kind.ANGLES, (v, out) -> out.right.set(v[0], v[1], v[2])),
    LEFT_ARM(Kind.ANGLES, (v, out) -> out.left.set(v[0], v[1], v[2])),
    RIGHT_LEG(Kind.ANGLES, (v, out) -> out.rightLeg.set(v[0], v[1], v[2])),
    LEFT_LEG(Kind.ANGLES, (v, out) -> out.leftLeg.set(v[0], v[1], v[2])),
    BEND(Kind.ANGLE, (v, out) -> out.bend += v[0]),
    TWIST(Kind.ANGLE, (v, out) -> out.twist += v[0]),
    LEAN(Kind.ANGLE, (v, out) -> out.lean += v[0]),
    SHOULDER_LIFT(Kind.LENGTH, (v, out) -> out.shoulderLift += v[0]),
    MOVE(Kind.OFFSET, (v, out) -> out.figure.set(v[0], v[1], v[2])),
    HEAD_MOVE(Kind.OFFSET, (v, out) -> out.headShift.set(v[0], v[1], v[2])),
    BODY_MOVE(Kind.OFFSET, (v, out) -> out.bodyShift.set(v[0], v[1], v[2])),
    RIGHT_ARM_MOVE(Kind.OFFSET, (v, out) -> out.rightShift.set(v[0], v[1], v[2])),
    LEFT_ARM_MOVE(Kind.OFFSET, (v, out) -> out.leftShift.set(v[0], v[1], v[2])),
    RIGHT_LEG_MOVE(Kind.OFFSET, (v, out) -> out.rightLegShift.set(v[0], v[1], v[2])),
    LEFT_LEG_MOVE(Kind.OFFSET, (v, out) -> out.leftLegShift.set(v[0], v[1], v[2]));

    static final float RADIANS = (float) (Math.PI / 180.0);
    static final Map<String, GestureChannel> BY_NAME = byName();

    enum Kind {
        ANGLE(1, 3600f, "a number of degrees"),
        ANGLES(3, 3600f, "[pitch, yaw, roll] in degrees"),
        LENGTH(1, 256f, "a number of pixels"),
        OFFSET(3, 256f, "[x, y, z] in pixels");

        private final int size;
        private final float limit;
        private final String expected;

        Kind(int size, float limit, String expected) {
            this.size = size;
            this.limit = limit;
            this.expected = expected;
        }
    }

    private interface Setter {
        void set(float[] value, GesturePose out);
    }

    private final Kind kind;
    private final Setter setter;

    GestureChannel(Kind kind, Setter setter) {
        this.kind = kind;
        this.setter = setter;
    }

    private static Map<String, GestureChannel> byName() {
        Map<String, GestureChannel> names = new LinkedHashMap<>();
        for (GestureChannel channel : values()) {
            names.put(channel.key(), channel);
        }
        return Collections.unmodifiableMap(names);
    }

    String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    int size() {
        return kind.size;
    }

    float limit() {
        return kind.limit;
    }

    String expected() {
        return kind.expected;
    }

    float unit(int axis) {
        return switch (kind) {
            case ANGLE, ANGLES -> RADIANS;
            case LENGTH -> 1f;
            case OFFSET -> axis == 1 ? -1f : 1f;
        };
    }

    void apply(float[] value, GesturePose out) {
        setter.set(value, out);
    }
}
