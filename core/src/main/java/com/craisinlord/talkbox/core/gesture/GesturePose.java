package com.craisinlord.talkbox.core.gesture;

public final class GesturePose {
    public float headPitch;
    public float headYaw;
    public float headRoll;
    public float bodyPitch;
    public float bodyYaw;
    public float bodyRoll;
    public float bend;
    public float twist;
    public float lean;
    public float shoulderLift;
    public final Arm right = new Arm();
    public final Arm left = new Arm();
    public final Arm rightLeg = new Arm();
    public final Arm leftLeg = new Arm();
    public final Shift figure = new Shift();
    public final Shift headShift = new Shift();
    public final Shift bodyShift = new Shift();
    public final Shift rightShift = new Shift();
    public final Shift leftShift = new Shift();
    public final Shift rightLegShift = new Shift();
    public final Shift leftLegShift = new Shift();
    private final Arm[] limbs = {right, left, rightLeg, leftLeg};
    private final Shift[] shifts = {figure, headShift, bodyShift, rightShift, leftShift, rightLegShift, leftLegShift};

    public static final class Arm {
        public float weight;
        public float pitch;
        public float yaw;
        public float roll;

        void set(float newPitch, float newYaw, float newRoll) {
            weight = 1f;
            pitch = newPitch;
            yaw = newYaw;
            roll = newRoll;
        }

        void clear() {
            weight = 0f;
            pitch = 0f;
            yaw = 0f;
            roll = 0f;
        }

        void layer(Arm over) {
            if (over.weight <= 0f) {
                return;
            }
            float kept = weight * (1f - over.weight);
            float total = kept + over.weight;
            pitch = (pitch * kept + over.pitch * over.weight) / total;
            yaw = (yaw * kept + over.yaw * over.weight) / total;
            roll = (roll * kept + over.roll * over.weight) / total;
            weight = total;
        }

        public float blendPitch(float base) {
            return base + (pitch - base) * weight;
        }

        public float blendYaw(float base) {
            return base + (yaw - base) * weight;
        }

        public float blendRoll(float base) {
            return base + (roll - base) * weight;
        }
    }

    public static final class Shift {
        public float x;
        public float y;
        public float z;

        void set(float newX, float newY, float newZ) {
            x = newX;
            y = newY;
            z = newZ;
        }

        void scale(float weight) {
            x *= weight;
            y *= weight;
            z *= weight;
        }

        void layer(Shift over) {
            x += over.x;
            y += over.y;
            z += over.z;
        }
    }

    public void clear() {
        headPitch = 0f;
        headYaw = 0f;
        headRoll = 0f;
        bodyPitch = 0f;
        bodyYaw = 0f;
        bodyRoll = 0f;
        bend = 0f;
        twist = 0f;
        lean = 0f;
        shoulderLift = 0f;
        for (Arm limb : limbs) {
            limb.clear();
        }
        for (Shift shift : shifts) {
            shift.set(0f, 0f, 0f);
        }
    }

    void scale(float weight) {
        headPitch *= weight;
        headYaw *= weight;
        headRoll *= weight;
        bodyPitch *= weight;
        bodyYaw *= weight;
        bodyRoll *= weight;
        bend *= weight;
        twist *= weight;
        lean *= weight;
        shoulderLift *= weight;
        for (Arm limb : limbs) {
            limb.weight *= weight;
        }
        for (Shift shift : shifts) {
            shift.scale(weight);
        }
    }

    void layer(GesturePose over) {
        headPitch += over.headPitch;
        headYaw += over.headYaw;
        headRoll += over.headRoll;
        bodyPitch += over.bodyPitch;
        bodyYaw += over.bodyYaw;
        bodyRoll += over.bodyRoll;
        bend += over.bend;
        twist += over.twist;
        lean += over.lean;
        shoulderLift += over.shoulderLift;
        for (int i = 0; i < limbs.length; i++) {
            limbs[i].layer(over.limbs[i]);
        }
        for (int i = 0; i < shifts.length; i++) {
            shifts[i].layer(over.shifts[i]);
        }
    }

    public boolean isFinite() {
        float sum = headPitch + headYaw + headRoll + bodyPitch + bodyYaw + bodyRoll + bend + twist + lean + shoulderLift;
        for (Arm limb : limbs) {
            sum += limb.pitch + limb.yaw + limb.roll;
        }
        for (Shift shift : shifts) {
            sum += shift.x + shift.y + shift.z;
        }
        return Float.isFinite(sum);
    }

    void bothArms(float pitch, float inward, float outward) {
        right.set(pitch, -inward, outward);
        left.set(pitch, inward, -outward);
    }
}
