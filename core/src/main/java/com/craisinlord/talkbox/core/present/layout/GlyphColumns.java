package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.present.effect.EffectRun;

final class GlyphColumns {
    final int count;
    final int[] codePoints;
    final int[] charIndices;
    final float[] x;
    final float[] y;
    final float[] advances;
    final float[] heights;
    final float[] scales;
    final int[] colors;
    final int[] fonts;
    final int[] flags;
    final float[] shake;
    final float[] shakeSpeed;
    final float[] waveAmplitude;
    final float[] waveSpeed;
    final float[] rainbowSpeed;
    final boolean[] whitespace;
    final EffectRun[][] effects;

    GlyphColumns(int count) {
        this.count = count;
        codePoints = new int[count];
        charIndices = new int[count];
        x = new float[count];
        y = new float[count];
        advances = new float[count];
        heights = new float[count];
        scales = new float[count];
        colors = new int[count];
        fonts = new int[count];
        flags = new int[count];
        shake = new float[count];
        shakeSpeed = new float[count];
        waveAmplitude = new float[count];
        waveSpeed = new float[count];
        rainbowSpeed = new float[count];
        whitespace = new boolean[count];
        effects = new EffectRun[count][];
    }
}
