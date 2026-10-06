package com.craisinlord.talkbox.core.present.layout;

import java.util.Arrays;

final class LayoutCells {
    static final byte GLYPH = 0;
    static final byte SPACE = 1;
    static final byte NEWLINE = 2;
    static final byte ICON = 3;

    byte[] kinds;
    float[] advances;
    float[] heights;
    float[] above;
    float[] below;
    int[] sources;
    boolean[] breaks;
    int count;

    LayoutCells(int initialCapacity) {
        int capacity = Math.max(4, initialCapacity);
        kinds = new byte[capacity];
        advances = new float[capacity];
        heights = new float[capacity];
        above = new float[capacity];
        below = new float[capacity];
        sources = new int[capacity];
        breaks = new boolean[capacity];
    }

    void add(byte kind, float advance, float height, int source) {
        add(kind, advance, height, FontExtents.NONE, 0f, source);
    }

    void add(byte kind, float advance, float height, FontExtents extents, float scale, int source) {
        if (count == kinds.length) {
            int capacity = count * 2;
            kinds = Arrays.copyOf(kinds, capacity);
            advances = Arrays.copyOf(advances, capacity);
            heights = Arrays.copyOf(heights, capacity);
            above = Arrays.copyOf(above, capacity);
            below = Arrays.copyOf(below, capacity);
            sources = Arrays.copyOf(sources, capacity);
            breaks = Arrays.copyOf(breaks, capacity);
        }
        kinds[count] = kind;
        advances[count] = advance;
        heights[count] = height;
        above[count] = extents.above() * scale;
        below[count] = extents.below() * scale;
        sources[count] = source;
        count++;
    }

    void breakBeforeLast() {
        breaks[count - 1] = true;
    }

    boolean isWordPart(int index) {
        return kinds[index] == GLYPH;
    }
}
