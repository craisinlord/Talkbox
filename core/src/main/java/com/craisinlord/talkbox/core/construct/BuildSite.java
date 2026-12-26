package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public sealed interface BuildSite {
    record Piece(String selector) implements BuildSite {
        public Piece {
            Objects.requireNonNull(selector, "selector");
        }

        @Override
        public String toString() {
            return "the piece " + selector;
        }
    }

    enum Side { NORTH, EAST, SOUTH, WEST }

    record Find(int radius, int slope, int gap, int sink, Side front) implements BuildSite {
        public static final int DEFAULT_RADIUS = 32;
        public static final int MAX_RADIUS = 96;
        public static final int DEFAULT_SLOPE = 2;
        public static final int MAX_SLOPE = 8;
        public static final int DEFAULT_GAP = 2;
        public static final int MAX_GAP = 8;
        public static final int DEFAULT_SINK = 1;
        public static final int MAX_SINK = 16;
        public static final Find DEFAULT = new Find(DEFAULT_RADIUS, DEFAULT_SLOPE, DEFAULT_GAP, DEFAULT_SINK, null);

        @Override
        public String toString() {
            return "a free place";
        }
    }

    record At(int x, int y, int z, int quarterTurns, TbId dimension) implements BuildSite {
        public At {
            quarterTurns = Math.floorMod(quarterTurns, 4);
        }

        @Override
        public String toString() {
            return x + " " + y + " " + z + (dimension == null ? "" : " in " + dimension);
        }
    }
}
