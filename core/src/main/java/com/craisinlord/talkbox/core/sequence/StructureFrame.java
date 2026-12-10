package com.craisinlord.talkbox.core.sequence;

import java.util.Objects;

public record StructureFrame(Vec3 center, Vec3 halfSize, int quarterTurns) {
    public static final Vec3 FALLBACK_HALF_SIZE = new Vec3(16, 8, 16);

    public StructureFrame {
        Objects.requireNonNull(center, "center");
        Objects.requireNonNull(halfSize, "halfSize");
        quarterTurns = Math.floorMod(quarterTurns, 4);
    }

    public static StructureFrame fromBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int quarterTurns) {
        Vec3 center = new Vec3((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
        double halfX = (maxX - minX) / 2;
        double halfY = (maxY - minY) / 2;
        double halfZ = (maxZ - minZ) / 2;
        boolean sideways = Math.floorMod(quarterTurns, 2) == 1;
        return new StructureFrame(center, new Vec3(sideways ? halfZ : halfX, halfY, sideways ? halfX : halfZ), quarterTurns);
    }

    public static StructureFrame around(Vec3 center) {
        return new StructureFrame(center, FALLBACK_HALF_SIZE, 0);
    }

    public Vec3 point(Vec3 offset, Anchor.Scale scale) {
        Vec3 local = switch (scale) {
            case SIZE -> new Vec3(offset.x() * halfSize.x(), offset.y() * halfSize.y(), offset.z() * halfSize.z());
            case FOOTPRINT -> new Vec3(offset.x() * halfSize.x(), offset.y(), offset.z() * halfSize.z());
            case BLOCKS -> offset;
        };
        double x = local.x();
        double z = local.z();
        for (int turn = 0; turn < quarterTurns; turn++) {
            double rotated = -z;
            z = x;
            x = rotated;
        }
        return center.add(new Vec3(x, local.y(), z));
    }
}
