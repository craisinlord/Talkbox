package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;
import java.util.Set;

public record PieceFrame(TbId structure, Set<TbId> structureTags, TbId template, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
        int quarterTurns) {
    private static final String[] ROTATIONS = {"none", "clockwise_90", "180", "counterclockwise_90"};

    public PieceFrame {
        Objects.requireNonNull(structure, "structure");
        structureTags = structureTags == null ? Set.of() : Set.copyOf(structureTags);
        int lowX = Math.min(minX, maxX);
        int lowY = Math.min(minY, maxY);
        int lowZ = Math.min(minZ, maxZ);
        maxX = Math.max(minX, maxX);
        maxY = Math.max(minY, maxY);
        maxZ = Math.max(minZ, maxZ);
        minX = lowX;
        minY = lowY;
        minZ = lowZ;
        quarterTurns = Math.floorMod(quarterTurns, 4);
    }

    public boolean contains(double x, double y, double z) {
        return x >= minX && x < maxX + 1.0 && y >= minY && y < maxY + 1.0 && z >= minZ && z < maxZ + 1.0;
    }

    public boolean intersects(PieceFrame other) {
        return minX <= other.maxX && maxX >= other.minX && minY <= other.maxY && maxY >= other.minY && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public Vec3 center() {
        return new Vec3((minX + maxX + 1) / 2.0, (minY + maxY + 1) / 2.0, (minZ + maxZ + 1) / 2.0);
    }

    public Vec3 toLocal(double x, double y, double z) {
        Vec3 center = center();
        double dx = x - center.x();
        double dz = z - center.z();
        for (int turn = 0; turn < quarterTurns; turn++) {
            double rotated = dz;
            dz = -dx;
            dx = rotated;
        }
        return new Vec3(dx, y - center.y(), dz);
    }

    public Vec3 toWorld(Vec3 local) {
        return frame().point(local, Anchor.Scale.BLOCKS);
    }

    public StructureFrame frame() {
        return StructureFrame.fromBox(minX, minY, minZ, maxX + 1.0, maxY + 1.0, maxZ + 1.0, quarterTurns);
    }

    public String rotationName() {
        return ROTATIONS[quarterTurns];
    }

    public String describe() {
        return (template == null ? "a piece without a template" : template.toString()) + " of " + structure + ", rotation " + rotationName()
                + ", box [" + minX + ", " + minY + ", " + minZ + "] to [" + maxX + ", " + maxY + ", " + maxZ + "]";
    }
}
