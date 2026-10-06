package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;

public interface PanelLayer {
    TbId texture();

    int textureWidth();

    int textureHeight();

    default boolean frames() {
        return false;
    }

    default boolean inFront() {
        return false;
    }

    default int tint() {
        return 0xFFFFFFFF;
    }

    default int tinted(int argb) {
        int tint = tint();
        if (tint == 0xFFFFFFFF) {
            return argb;
        }
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            result |= ((argb >>> shift & 0xFF) * (tint >>> shift & 0xFF) + 127) / 255 << shift;
        }
        return result;
    }

    void emit(float x, float y, float width, float height, QuadSink sink);

    @FunctionalInterface
    interface QuadSink {
        void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, boolean turned);
    }
}
