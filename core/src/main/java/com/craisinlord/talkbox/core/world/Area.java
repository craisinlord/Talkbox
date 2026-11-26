package com.craisinlord.talkbox.core.world;

public sealed interface Area {
    boolean contains(double x, double y, double z);

    double minHorizontalThickness();

    double westX();

    double eastX();

    double northZ();

    double southZ();

    record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) implements Area {
        public Box {
            int lowX = Math.min(minX, maxX);
            int lowY = Math.min(minY, maxY);
            int lowZ = Math.min(minZ, maxZ);
            maxX = Math.max(minX, maxX);
            maxY = Math.max(minY, maxY);
            maxZ = Math.max(minZ, maxZ);
            minX = lowX;
            minY = lowY;
            minZ = lowZ;
        }

        public static Box of(int x1, int y1, int z1, int x2, int y2, int z2) {
            return new Box(x1, y1, z1, x2, y2, z2);
        }

        @Override
        public boolean contains(double x, double y, double z) {
            return x >= minX && x < maxX + 1.0 && y >= minY && y < maxY + 1.0 && z >= minZ && z < maxZ + 1.0;
        }

        @Override
        public double minHorizontalThickness() {
            return Math.min(maxX - minX + 1.0, maxZ - minZ + 1.0);
        }

        @Override
        public double westX() {
            return minX;
        }

        @Override
        public double eastX() {
            return maxX + 1.0;
        }

        @Override
        public double northZ() {
            return minZ;
        }

        @Override
        public double southZ() {
            return maxZ + 1.0;
        }
    }

    record Sphere(double x, double y, double z, double radius) implements Area {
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
        public double minHorizontalThickness() {
            return radius * 2.0;
        }

        @Override
        public double westX() {
            return x - radius;
        }

        @Override
        public double eastX() {
            return x + radius;
        }

        @Override
        public double northZ() {
            return z - radius;
        }

        @Override
        public double southZ() {
            return z + radius;
        }
    }
}
