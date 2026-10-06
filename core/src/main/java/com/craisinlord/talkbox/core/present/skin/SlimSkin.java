package com.craisinlord.talkbox.core.present.skin;

import java.util.function.IntBinaryOperator;

public final class SlimSkin {
    private static final int VISIBLE_ALPHA = 26;
    private static final int[][] WIDE_ONLY = {{54, 20, 2, 12}, {46, 52, 2, 12}};
    private static final int[][] ARMS = {{40, 16}, {40, 32}, {32, 48}, {48, 48}};
    private static final int[][] FACES = {{4, 0, 3, 4, 4, 4}, {7, 0, 3, 8, 4, 4}, {4, 4, 3, 4, 4, 12}, {7, 4, 4, 8, 4, 12}, {11, 4, 3, 12, 4, 12}};

    private SlimSkin() {}

    public static boolean isSlim(int width, int height, IntBinaryOperator pixel) {
        if (width != height || width < LegacySkin.UNIT_SIZE || width % LegacySkin.UNIT_SIZE != 0) {
            return false;
        }
        int scale = width / LegacySkin.UNIT_SIZE;
        for (int[] area : WIDE_ONLY) {
            for (int y = area[1] * scale; y < (area[1] + area[3]) * scale; y++) {
                for (int x = area[0] * scale; x < (area[0] + area[2]) * scale; x++) {
                    if (pixel.applyAsInt(x, y) >>> 24 >= VISIBLE_ALPHA) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static int[] toWide(int[] pixels, int size) {
        if (size < LegacySkin.UNIT_SIZE || size % LegacySkin.UNIT_SIZE != 0 || pixels.length != size * size) {
            throw new IllegalArgumentException("Not a skin: " + pixels.length + " pixels, width " + size);
        }
        int[] wide = pixels.clone();
        int scale = size / LegacySkin.UNIT_SIZE;
        for (int[] arm : ARMS) {
            for (int[] face : FACES) {
                int fromX = (arm[0] + face[0]) * scale;
                int toX = (arm[0] + face[3]) * scale;
                int top = (arm[1] + face[1]) * scale;
                for (int y = top; y < top + face[5] * scale; y++) {
                    for (int x = 0; x < face[4] * scale; x++) {
                        wide[y * size + toX + x] = pixels[y * size + fromX + (2 * x + 1) * face[2] / (2 * face[4])];
                    }
                }
            }
        }
        return wide;
    }
}
