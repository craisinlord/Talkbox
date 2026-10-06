package com.craisinlord.talkbox.core.style;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public record PictureSize(int width, int height) {
    public static final PictureSize UNKNOWN = new PictureSize(0, 0);

    private static final int HEADER = 24;
    private static final long PNG = 0x89504E470D0A1A0AL;

    public static PictureSize readPng(InputStream in) throws IOException {
        byte[] header = in.readNBytes(HEADER);
        ByteBuffer buffer = ByteBuffer.wrap(header);
        if (header.length < HEADER || buffer.getLong(0) != PNG) {
            return UNKNOWN;
        }
        int width = buffer.getInt(16);
        int height = buffer.getInt(20);
        return width <= 0 || height <= 0 ? UNKNOWN : new PictureSize(width, height);
    }

    public int heightAt(int shownWidth, int fallback) {
        return width == 0 ? fallback : Math.max(1, Math.round(shownWidth * (float) height / width));
    }
}
