package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.style.PanelLayer.QuadSink;

final class PanelGeometry {
    private PanelGeometry() {}

    static void nineSlice(Insets in, int texW, int texH, float x, float y, float width, float height, QuadSink sink) {
        if (width <= 0 || height <= 0) {
            return;
        }
        float left = Math.min(in.left(), width / 2f);
        float right = Math.min(in.right(), width / 2f);
        float top = Math.min(in.top(), height / 2f);
        float bottom = Math.min(in.bottom(), height / 2f);
        int centerW = texW - in.left() - in.right();
        int centerH = texH - in.top() - in.bottom();
        float x1 = x + left;
        float x2 = x + width - right;
        float y1 = y + top;
        float y2 = y + height - bottom;
        piece(sink, x, y, x1, y1, 0, 0, left, top);
        piece(sink, x2, y, x + width, y1, texW - right, 0, texW, top);
        piece(sink, x, y2, x1, y + height, 0, texH - bottom, left, texH);
        piece(sink, x2, y2, x + width, y + height, texW - right, texH - bottom, texW, texH);
        if (centerW > 0) {
            tile(sink, x1, y, x2, y1, in.left(), 0, centerW, top);
            tile(sink, x1, y2, x2, y + height, in.left(), texH - bottom, centerW, bottom);
        }
        if (centerH > 0) {
            tile(sink, x, y1, x1, y2, 0, in.top(), left, centerH);
            tile(sink, x2, y1, x + width, y2, texW - right, in.top(), right, centerH);
        }
        if (centerW > 0 && centerH > 0) {
            tile(sink, x1, y1, x2, y2, in.left(), in.top(), centerW, centerH);
        }
    }

    static void tile(QuadSink sink, float x0, float y0, float x1, float y1, float u, float v, float tileW, float tileH) {
        if (tileW <= 0 || tileH <= 0) {
            return;
        }
        boolean stretchX = tileW <= 1f;
        boolean stretchY = tileH <= 1f;
        float stepX = stretchX ? x1 - x0 : tileW;
        float stepY = stretchY ? y1 - y0 : tileH;
        if (stepX <= 0 || stepY <= 0) {
            return;
        }
        for (float ty = y0; ty < y1; ty += stepY) {
            float h = Math.min(stepY, y1 - ty);
            float tileV = stretchY ? tileH : h;
            for (float tx = x0; tx < x1; tx += stepX) {
                float w = Math.min(stepX, x1 - tx);
                piece(sink, tx, ty, tx + w, ty + h, u, v, u + (stretchX ? tileW : w), v + tileV);
            }
        }
    }

    static void tileTurned(QuadSink sink, float x0, float y0, float x1, float y1, float u, float v, float tileU, float tileV) {
        boolean stretch = tileV <= 1f;
        float step = stretch ? x1 - x0 : tileV;
        if (step <= 0 || y1 <= y0) {
            return;
        }
        float depth = tileU <= 1f ? tileU : Math.min(y1 - y0, tileU);
        for (float tx = x0; tx < x1; tx += step) {
            float w = Math.min(step, x1 - tx);
            sink.quad(tx, y0, tx + w, y1, u, stretch ? v : v + tileV - w, u + depth, v + tileV, true);
        }
    }

    private static void piece(QuadSink sink, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        if (x1 > x0 && y1 > y0) {
            sink.quad(x0, y0, x1, y1, u0, v0, u1, v1, false);
        }
    }
}
