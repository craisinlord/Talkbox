package com.craisinlord.talkbox.core.present.layout;

final class IconColumns {
    final int count;
    final int[] items;
    final int[] charIndices;
    final float[] x;
    final float[] y;
    final float[] sizes;

    IconColumns(int count) {
        this.count = count;
        items = new int[count];
        charIndices = new int[count];
        x = new float[count];
        y = new float[count];
        sizes = new float[count];
    }
}
