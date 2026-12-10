package com.craisinlord.talkbox.core.world;

public sealed interface LocalArea {
    boolean contains(double x, double y, double z);

    double largestSpan();

    double minHorizontalThickness();

    record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) implements LocalArea {
        public Box {
            double lowX = Math.min(minX, maxX);
            double lowY = Math.min(minY, maxY);
            double lowZ = Math.min(minZ, maxZ);
            maxX = Math.max(minX, maxX);
            maxY = Math.max(minY, maxY);
            maxZ = Math.max(minZ, maxZ);
            minX = lowX;
            minY = lowY;
            minZ = lowZ;
        }

        @Override
        public boolean contains(double x, double y, double z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }

        @Override
        public double largestSpan() {
            return Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        }

        @Override
        public double minHorizontalThickness() {
            return Math.min(maxX - minX, maxZ - minZ);
        }
    }

    record Sphere(double x, double y, double z, double radius) implements LocalArea {
        public Sphere {
            if (!(radius > 0)) {
                throw new IllegalArgumentException("Sphere radius must be above 0");
            }
        }

        @Override
        public boolean contains(double px, double py, double pz) {
            double dx = px - x;
            double dy = py - y;
            double dz = pz - z;
            return dx * dx + dy * dy + dz * dz <= radius * radius;
        }

        @Override
        public double largestSpan() {
            return radius * 2.0;
        }

        @Override
        public double minHorizontalThickness() {
            return radius * 2.0;
        }
    }
}
