package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ParseContext;

final class TinyTiles {
    private static final int SMALL_AREA = 8;
    private static final int SMALL_STRIP = 4;

    private TinyTiles() {}

    static void warnArea(int width, int height, ParseContext ctx) {
        warn(width, "wide", SMALL_AREA, ctx);
        warn(height, "tall", SMALL_AREA, ctx);
    }

    static void warnStrip(int width, int height, ParseContext ctx) {
        warn(width, "wide", SMALL_STRIP, ctx);
        warn(height, "tall", SMALL_STRIP, ctx);
    }

    private static void warn(int tile, String direction, int enough, ParseContext ctx) {
        if (tile > 1 && tile < enough) {
            ctx.warn("The repeating part is only " + tile + " px " + direction + ", which is slow to draw; make it 1 px or at least "
                    + enough + " px");
        }
    }
}
