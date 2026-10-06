package com.craisinlord.talkbox.core.present.draw;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.effect.EffectScratch;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class DrawList {
    public static final int DEFAULT_GLYPH_CAPACITY = 128;
    public static final int DEFAULT_ICON_CAPACITY = 8;
    public static final int DEFAULT_QUAD_CAPACITY = 32;

    private int[] glyphCodePoints;
    private float[] glyphX;
    private float[] glyphAdvances;
    private float[] glyphY;
    private int[] glyphColors;
    private float[] glyphScales;
    private int[] glyphFonts;
    private int[] glyphFlags;
    private int glyphCount;

    private int[] iconItems;
    private float[] iconX;
    private float[] iconY;
    private float[] iconSizes;
    private int[] iconColors;
    private int iconCount;

    private float[] quadLeft;
    private float[] quadTop;
    private float[] quadRight;
    private float[] quadBottom;
    private int[] quadColors;
    private int quadCount;

    private final EffectScratch effects = new EffectScratch();
    private List<TbId> fonts = List.of();
    private List<TbId> items = List.of();
    private int growthCount;

    EffectScratch effects() {
        return effects;
    }

    public DrawList() {
        this(DEFAULT_GLYPH_CAPACITY, DEFAULT_ICON_CAPACITY, DEFAULT_QUAD_CAPACITY);
    }

    public DrawList(int glyphCapacity, int iconCapacity, int quadCapacity) {
        int glyphs = Math.max(1, glyphCapacity);
        int icons = Math.max(1, iconCapacity);
        int quads = Math.max(1, quadCapacity);
        glyphCodePoints = new int[glyphs];
        glyphX = new float[glyphs];
        glyphAdvances = new float[glyphs];
        glyphY = new float[glyphs];
        glyphColors = new int[glyphs];
        glyphScales = new float[glyphs];
        glyphFonts = new int[glyphs];
        glyphFlags = new int[glyphs];
        iconItems = new int[icons];
        iconX = new float[icons];
        iconY = new float[icons];
        iconSizes = new float[icons];
        iconColors = new int[icons];
        quadLeft = new float[quads];
        quadTop = new float[quads];
        quadRight = new float[quads];
        quadBottom = new float[quads];
        quadColors = new int[quads];
    }

    public void reset(List<TbId> fontTable, List<TbId> itemTable) {
        fonts = Objects.requireNonNull(fontTable, "fontTable");
        items = Objects.requireNonNull(itemTable, "itemTable");
        clear();
    }

    public void clear() {
        glyphCount = 0;
        iconCount = 0;
        quadCount = 0;
    }

    public boolean isEmpty() {
        return glyphCount == 0 && iconCount == 0 && quadCount == 0;
    }

    public void addGlyph(int codePoint, float x, float y, float advance, int argb, float scale, int fontIndex, int flags) {
        if (glyphCount == glyphCodePoints.length) {
            growGlyphs();
        }
        int i = glyphCount++;
        glyphCodePoints[i] = codePoint;
        glyphX[i] = x;
        glyphAdvances[i] = advance;
        glyphY[i] = y;
        glyphColors[i] = argb;
        glyphScales[i] = scale;
        glyphFonts[i] = fontIndex;
        glyphFlags[i] = flags;
    }

    public void addIcon(int itemIndex, float x, float y, float size, int argb) {
        if (iconCount == iconItems.length) {
            growIcons();
        }
        int i = iconCount++;
        iconItems[i] = itemIndex;
        iconX[i] = x;
        iconY[i] = y;
        iconSizes[i] = size;
        iconColors[i] = argb;
    }

    public void addQuad(float left, float top, float right, float bottom, int argb) {
        if (quadCount == quadColors.length) {
            growQuads();
        }
        int i = quadCount++;
        quadLeft[i] = left;
        quadTop[i] = top;
        quadRight[i] = right;
        quadBottom[i] = bottom;
        quadColors[i] = argb;
    }

    public int glyphCount() {
        return glyphCount;
    }

    public int glyphCodePoint(int index) {
        return glyphCodePoints[index];
    }

    public float glyphX(int index) {
        return glyphX[index];
    }

    public float glyphAdvance(int index) {
        return glyphAdvances[index];
    }

    public float glyphY(int index) {
        return glyphY[index];
    }

    public int glyphColor(int index) {
        return glyphColors[index];
    }

    public float glyphScale(int index) {
        return glyphScales[index];
    }

    public int glyphFont(int index) {
        return glyphFonts[index];
    }

    public int glyphFlags(int index) {
        return glyphFlags[index];
    }

    public int iconCount() {
        return iconCount;
    }

    public int iconItem(int index) {
        return iconItems[index];
    }

    public float iconX(int index) {
        return iconX[index];
    }

    public float iconY(int index) {
        return iconY[index];
    }

    public float iconSize(int index) {
        return iconSizes[index];
    }

    public int iconColor(int index) {
        return iconColors[index];
    }

    public int quadCount() {
        return quadCount;
    }

    public float quadLeft(int index) {
        return quadLeft[index];
    }

    public float quadTop(int index) {
        return quadTop[index];
    }

    public float quadRight(int index) {
        return quadRight[index];
    }

    public float quadBottom(int index) {
        return quadBottom[index];
    }

    public int quadColor(int index) {
        return quadColors[index];
    }

    public int fontCount() {
        return fonts.size();
    }

    public TbId font(int fontIndex) {
        return fonts.get(fontIndex);
    }

    public int itemCount() {
        return items.size();
    }

    public TbId item(int itemIndex) {
        return items.get(itemIndex);
    }

    public int growthCount() {
        return growthCount;
    }

    public int glyphCapacity() {
        return glyphCodePoints.length;
    }

    private void growGlyphs() {
        int capacity = glyphCodePoints.length * 2;
        glyphCodePoints = Arrays.copyOf(glyphCodePoints, capacity);
        glyphX = Arrays.copyOf(glyphX, capacity);
        glyphAdvances = Arrays.copyOf(glyphAdvances, capacity);
        glyphY = Arrays.copyOf(glyphY, capacity);
        glyphColors = Arrays.copyOf(glyphColors, capacity);
        glyphScales = Arrays.copyOf(glyphScales, capacity);
        glyphFonts = Arrays.copyOf(glyphFonts, capacity);
        glyphFlags = Arrays.copyOf(glyphFlags, capacity);
        growthCount++;
    }

    private void growIcons() {
        int capacity = iconItems.length * 2;
        iconItems = Arrays.copyOf(iconItems, capacity);
        iconX = Arrays.copyOf(iconX, capacity);
        iconY = Arrays.copyOf(iconY, capacity);
        iconSizes = Arrays.copyOf(iconSizes, capacity);
        iconColors = Arrays.copyOf(iconColors, capacity);
        growthCount++;
    }

    private void growQuads() {
        int capacity = quadColors.length * 2;
        quadLeft = Arrays.copyOf(quadLeft, capacity);
        quadTop = Arrays.copyOf(quadTop, capacity);
        quadRight = Arrays.copyOf(quadRight, capacity);
        quadBottom = Arrays.copyOf(quadBottom, capacity);
        quadColors = Arrays.copyOf(quadColors, capacity);
        growthCount++;
    }
}
