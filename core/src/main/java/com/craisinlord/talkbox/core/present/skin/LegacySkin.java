package com.craisinlord.talkbox.core.present.skin;

public final class LegacySkin {
    public static final int UNIT_SIZE = 64;
    private static final int OPAQUE_ENOUGH = 128;
    private static final int COLOR_MASK = 0x00FFFFFF;
    private static final int[][] LIMBS = {
        {4, 16, 16, 32, 4, 4}, {8, 16, 16, 32, 4, 4}, {0, 20, 24, 32, 4, 12}, {4, 20, 16, 32, 4, 12},
        {8, 20, 8, 32, 4, 12}, {12, 20, 16, 32, 4, 12}, {44, 16, -8, 32, 4, 4}, {48, 16, -8, 32, 4, 4},
        {40, 20, 0, 32, 4, 12}, {44, 20, -8, 32, 4, 12}, {48, 20, -16, 32, 4, 12}, {52, 20, -8, 32, 4, 12}
    };

    private LegacySkin() {}

    public static boolean isLegacy(int width, int height) {
        return width >= UNIT_SIZE && width % UNIT_SIZE == 0 && height * 2 == width;
    }

    public static int[] toSquare(int[] pixels, int width) {
        if (!isLegacy(width, width / 2) || pixels.length != width * width / 2) {
            throw new IllegalArgumentException("Not a legacy skin: " + pixels.length + " pixels, width " + width);
        }
        int[] square = new int[width * width];
        System.arraycopy(pixels, 0, square, 0, pixels.length);
        int scale = width / UNIT_SIZE;
        for (int[] limb : LIMBS) {
            copyMirrored(square, width, limb, scale);
        }
        clearOpaqueHat(square, width, scale);
        return square;
    }

    private static void copyMirrored(int[] pixels, int size, int[] limb, int scale) {
        int fromX = limb[0] * scale;
        int fromY = limb[1] * scale;
        int toX = fromX + limb[2] * scale;
        int toY = fromY + limb[3] * scale;
        int width = limb[4] * scale;
        int height = limb[5] * scale;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[(toY + y) * size + toX + width - 1 - x] = pixels[(fromY + y) * size + fromX + x];
            }
        }
    }

    private static void clearOpaqueHat(int[] pixels, int size, int scale) {
        int left = 32 * scale;
        int bottom = 16 * scale;
        for (int y = 0; y < bottom; y++) {
            for (int x = left; x < size; x++) {
                if (pixels[y * size + x] >>> 24 < OPAQUE_ENOUGH) {
                    return;
                }
            }
        }
        for (int y = 0; y < bottom; y++) {
            for (int x = left; x < size; x++) {
                pixels[y * size + x] &= COLOR_MASK;
            }
        }
    }
}
