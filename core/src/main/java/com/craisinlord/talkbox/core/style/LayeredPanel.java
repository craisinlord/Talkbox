package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;

public record LayeredPanel(Insets slices, List<PanelLayer> layers) implements Panel {
    public static final int MAX_LAYERS = 64;
    public static final TbId WHITE = TbId.talkbox("textures/gui/white.png");

    public LayeredPanel {
        Objects.requireNonNull(slices, "slices");
        layers = List.copyOf(layers);
        if (layers.size() > MAX_LAYERS) {
            throw new IllegalArgumentException("A picture can have at most " + MAX_LAYERS + " layers");
        }
    }

    @Override
    public int frame() {
        return Math.max(Math.max(slices.left(), slices.right()), Math.max(slices.top(), slices.bottom()));
    }

    @Override
    public int opening() {
        return Math.min(Math.min(slices.left(), slices.right()), Math.min(slices.top(), slices.bottom()));
    }

    @Override
    public int bottomFrame() {
        return slices.bottom();
    }

    public enum Side { ALL, TOP, BOTTOM, LEFT, RIGHT }

    public enum Anchor {
        TOP_LEFT(0, 0), TOP(1, 0), TOP_RIGHT(2, 0), LEFT(0, 1), CENTER(1, 1), RIGHT(2, 1), BOTTOM_LEFT(0, 2), BOTTOM(1, 2), BOTTOM_RIGHT(2, 2);

        private final int across;
        private final int down;

        Anchor(int across, int down) {
            this.across = across;
            this.down = down;
        }

        float left(float boxX, float boxWidth, int width, int offset) {
            return place(across, boxX, boxWidth, width, offset);
        }

        float top(float boxY, float boxHeight, int height, int offset) {
            return place(down, boxY, boxHeight, height, offset);
        }

        private static float place(int where, float start, float length, int size, int offset) {
            return switch (where) {
                case 0 -> start + offset;
                case 1 -> start + (float) Math.floor((length - size) / 2f) + offset;
                default -> start + length - size - offset;
            };
        }
    }

    public record Source(TbId texture, int textureWidth, int textureHeight, boolean frames, int u, int v, int width, int height,
            int tint) {
        public Source {
            Objects.requireNonNull(texture, "texture");
            if (textureWidth <= 0 || textureHeight <= 0 || width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Texture and region sizes must be positive");
            }
            if (u < 0 || v < 0 || u + width > textureWidth || v + height > textureHeight) {
                throw new IllegalArgumentException("The region reaches outside the texture size " + textureWidth + "x" + textureHeight);
            }
        }

        public static Source color(int argb) {
            return new Source(WHITE, 16, 16, false, 0, 0, 1, 1, argb);
        }
    }

    private interface Sourced extends PanelLayer {
        Source source();

        @Override
        default TbId texture() {
            return source().texture();
        }

        @Override
        default int textureWidth() {
            return source().textureWidth();
        }

        @Override
        default int textureHeight() {
            return source().textureHeight();
        }

        @Override
        default boolean frames() {
            return source().frames();
        }

        @Override
        default int tint() {
            return source().tint();
        }
    }

    public record Fill(Source source, int inset, Side side, int size) implements Sourced {
        @Override
        public void emit(float x, float y, float width, float height, QuadSink sink) {
            float x0 = x + inset;
            float y0 = y + inset;
            float x1 = x + width - inset;
            float y1 = y + height - inset;
            switch (side) {
                case TOP -> y1 = Math.min(y1, y0 + size);
                case BOTTOM -> y0 = Math.max(y0, y1 - size);
                case LEFT -> x1 = Math.min(x1, x0 + size);
                case RIGHT -> x0 = Math.max(x0, x1 - size);
                default -> { }
            }
            PanelGeometry.tile(sink, x0, y0, x1, y1, source.u(), source.v(), source.width(), source.height());
        }
    }

    public record Edges(Source source, int inset, int size, boolean turn) implements Sourced {
        @Override
        public boolean inFront() {
            return true;
        }

        @Override
        public void emit(float x, float y, float width, float height, QuadSink sink) {
            float x0 = x + inset;
            float y0 = y + inset;
            float x1 = x + width - inset;
            float y1 = y + height - inset;
            float sizeX = Math.min(size, (x1 - x0) / 2f);
            float sizeY = Math.min(size, (y1 - y0) / 2f);
            if (sizeX <= 0 || sizeY <= 0) {
                return;
            }
            if (turn) {
                PanelGeometry.tileTurned(sink, x0, y0, x1, y0 + sizeY, source.u(), source.v(), source.width(), source.height());
                PanelGeometry.tileTurned(sink, x0, y1 - sizeY, x1, y1, source.u(), source.v(), source.width(), source.height());
            } else {
                PanelGeometry.tile(sink, x0, y0, x1, y0 + sizeY, source.u(), source.v(), source.width(), source.height());
                PanelGeometry.tile(sink, x0, y1 - sizeY, x1, y1, source.u(), source.v(), source.width(), source.height());
            }
            PanelGeometry.tile(sink, x0, y0 + sizeY, x0 + sizeX, y1 - sizeY, source.u(), source.v(), source.width(), source.height());
            PanelGeometry.tile(sink, x1 - sizeX, y0 + sizeY, x1, y1 - sizeY, source.u(), source.v(), source.width(), source.height());
        }
    }

    public record Corners(Source source, int inset, int width, int height) implements Sourced {
        @Override
        public boolean inFront() {
            return true;
        }

        @Override
        public void emit(float x, float y, float boxWidth, float boxHeight, QuadSink sink) {
            float left = x + inset;
            float top = y + inset;
            float right = x + boxWidth - inset - width;
            float bottom = y + boxHeight - inset - height;
            at(left, top, sink);
            at(right, top, sink);
            at(left, bottom, sink);
            at(right, bottom, sink);
        }

        private void at(float x, float y, QuadSink sink) {
            sink.quad(x, y, x + width, y + height, source.u(), source.v(), source.u() + source.width(), source.v() + source.height(), false);
        }
    }

    public record Picture(Source source, Anchor anchor, int x, int y, boolean flip) implements Sourced {
        @Override
        public void emit(float boxX, float boxY, float width, float height, QuadSink sink) {
            float left = anchor.left(boxX, width, source.width(), x);
            float top = anchor.top(boxY, height, source.height(), y);
            float u0 = source.u();
            float u1 = u0 + source.width();
            sink.quad(left, top, left + source.width(), top + source.height(), flip ? u1 : u0, source.v(), flip ? u0 : u1,
                    source.v() + source.height(), false);
        }
    }

    public record Shadow(Picture picture) implements Sourced {
        private static final int COLOR = 0x5A000000;

        @Override
        public Source source() {
            return picture.source();
        }

        @Override
        public int tint() {
            return COLOR;
        }

        @Override
        public void emit(float boxX, float boxY, float width, float height, QuadSink sink) {
            picture.emit(boxX + 1f, boxY + 1f, width, height, sink);
        }
    }

    public record Slices(Source source, int inset, Insets slices) implements Sourced {
        public Slices {
            if (slices.horizontal() > source.textureWidth() || slices.vertical() > source.textureHeight()) {
                throw new IllegalArgumentException("Slice insets exceed the texture size");
            }
        }

        @Override
        public void emit(float x, float y, float width, float height, QuadSink sink) {
            PanelGeometry.nineSlice(slices, source.textureWidth(), source.textureHeight(), x + inset, y + inset, width - inset * 2f,
                    height - inset * 2f, sink);
        }
    }
}
