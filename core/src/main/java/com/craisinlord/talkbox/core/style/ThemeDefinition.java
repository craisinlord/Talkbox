package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ThemeDefinition(
        TbId id,
        TbId parent,
        Panel box,
        Panel namePlate,
        Insets padding,
        int textColor,
        int nameColor,
        ChoiceColors choiceColors,
        ContinueIndicator continueIndicator,
        float boxOpacity,
        Transition openAnimation,
        Transition closeAnimation,
        PortraitPlacement portraitPlacement,
        int maxTextWidth,
        Palette palette,
        ThemeDecoration decoration) {
    public static final int CURRENT_FORMAT = 1;
    public static final TbId DEFAULT_ID = TbId.talkbox("default");
    public static final TbId HIGH_CONTRAST_ID = TbId.talkbox("high_contrast");
    private static final float FRAME_GAP = 3f;
    public static final ThemeDefinition FALLBACK = new ThemeDefinition(
            DEFAULT_ID,
            null,
            new NineSlice(TbId.talkbox("textures/gui/theme/default/box.png"), Insets.uniform(4), 32, 32),
            new NineSlice(TbId.talkbox("textures/gui/theme/default/name_plate.png"), Insets.uniform(3), 32, 16),
            Insets.uniform(8),
            0xFFFFFFFF,
            0xFFFFFF55,
            new ChoiceColors(0xFFE0E0E0, 0xFFFFFF55, 0xFF707070, 0xFFA0A0A0),
            new ContinueIndicator(TbId.talkbox("textures/gui/theme/default/continue.png"), IndicatorAnimation.BOB, 800),
            0.9f,
            new Transition(TransitionKind.FADE, 150),
            new Transition(TransitionKind.FADE, 100),
            PortraitPlacement.LEFT,
            300,
            new Palette(Map.of(
                    "accent", 0xFF55FFFF,
                    "muted", 0xFFAAAAAA,
                    "danger", 0xFFFF5555,
                    "success", 0xFF55FF55,
                    "warning", 0xFFFFAA00)),
            ThemeDecoration.NONE);

    public ThemeDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(box, "box");
        Objects.requireNonNull(namePlate, "namePlate");
        Objects.requireNonNull(padding, "padding");
        Objects.requireNonNull(choiceColors, "choiceColors");
        Objects.requireNonNull(continueIndicator, "continueIndicator");
        Objects.requireNonNull(openAnimation, "openAnimation");
        Objects.requireNonNull(closeAnimation, "closeAnimation");
        Objects.requireNonNull(portraitPlacement, "portraitPlacement");
        palette = palette == null ? Palette.EMPTY : palette;
        decoration = decoration == null ? ThemeDecoration.NONE : decoration;
        if (boxOpacity < 0 || boxOpacity > 1) {
            throw new IllegalArgumentException("boxOpacity must be within 0..1");
        }
        if (maxTextWidth <= 0) {
            throw new IllegalArgumentException("maxTextWidth must be positive");
        }
    }

    public ThemeDefinition withIdentity(TbId newId, TbId newParent) {
        return new ThemeDefinition(newId, newParent, box, namePlate, padding, textColor, nameColor, choiceColors,
                continueIndicator, boxOpacity, openAnimation, closeAnimation, portraitPlacement, maxTextWidth, palette, decoration);
    }

    public float contentPadding(float base) {
        return box.frame() == 0 ? base : Math.max(base, box.frame() + FRAME_GAP);
    }

    public Insets dialoguePadding(float boxWidth) {
        if (!decoration.shown(boxWidth)) {
            return padding;
        }
        return new Insets(padding.left(), padding.top(), padding.right() + decoration.room(), padding.bottom());
    }

    public int dialogueWidth(int available) {
        int plain = maxTextWidth + padding.horizontal();
        int decorated = Math.min(available, plain + decoration.room());
        return decoration.shown(decorated) ? decorated : Math.min(available, plain);
    }

    public record NineSlice(TbId texture, Insets slices, int textureWidth, int textureHeight) implements Panel, PanelLayer {
        public NineSlice {
            Objects.requireNonNull(texture, "texture");
            Objects.requireNonNull(slices, "slices");
            if (textureWidth <= 0 || textureHeight <= 0) {
                throw new IllegalArgumentException("Texture size must be positive");
            }
            if (slices.horizontal() > textureWidth || slices.vertical() > textureHeight) {
                throw new IllegalArgumentException("Slice insets exceed the texture size");
            }
        }

        @Override
        public List<PanelLayer> layers() {
            return List.of(this);
        }

        @Override
        public void emit(float x, float y, float width, float height, QuadSink sink) {
            PanelGeometry.nineSlice(slices, textureWidth, textureHeight, x, y, width, height, sink);
        }
    }

    public record ChoiceColors(int normal, int hover, int locked, int dimmed) {}

    public record ContinueIndicator(Panel picture, IndicatorAnimation animation, int periodMs) {
        public static final int SIZE = 8;

        public ContinueIndicator(TbId texture, IndicatorAnimation animation, int periodMs) {
            this(new NineSlice(texture, Insets.ZERO, SIZE, SIZE), animation, periodMs);
        }

        public ContinueIndicator {
            Objects.requireNonNull(picture, "picture");
            Objects.requireNonNull(animation, "animation");
            if (periodMs <= 0) {
                throw new IllegalArgumentException("periodMs must be positive");
            }
        }
    }

    public record Transition(TransitionKind kind, int durationMs) {
        public static final Transition NONE = new Transition(TransitionKind.NONE, 0);

        public Transition {
            Objects.requireNonNull(kind, "kind");
            if (durationMs < 0) {
                throw new IllegalArgumentException("durationMs must not be negative");
            }
        }
    }

    public enum IndicatorAnimation { NONE, BOB, BLINK }

    public enum TransitionKind { NONE, FADE, SLIDE, POP }

    public enum PortraitPlacement { LEFT, RIGHT, NONE }
}
