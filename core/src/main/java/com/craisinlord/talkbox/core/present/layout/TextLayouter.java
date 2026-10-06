package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.draw.GlyphFlags;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions.Alignment;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.text.StyledText.Event;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class TextLayouter {
    public static final String ITEM_EVENT = "item";
    public static final String ITEM_NAMESPACE = "minecraft";

    private TextLayouter() {}

    public static TextLayout layout(StyledText text, LayoutOptions options, ColorResolver colors, GlyphMetrics metrics) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(colors, "colors");
        Objects.requireNonNull(metrics, "metrics");
        IdTable fonts = new IdTable();
        fonts.intern(options.defaultFont());
        IdTable items = new IdTable();
        GlyphStyleTable styles = GlyphStyleTable.resolve(text, options.baseColor(), colors, fonts, options.inlineFonts());
        List<int[]> iconSlots = new ArrayList<>();
        LayoutCells cells = buildCells(text, styles, fonts, items, iconSlots, metrics, options.textScale());
        LineBreaker lines = LineBreaker.wrap(cells, options.maxWidth());
        return position(text, options, metrics, styles, fonts, items, iconSlots, cells, lines);
    }

    private static LayoutCells buildCells(StyledText text, GlyphStyleTable styles, IdTable fonts, IdTable items,
            List<int[]> iconSlots, GlyphMetrics metrics, float textScale) {
        String content = text.text();
        int length = content.length();
        List<Event> iconEvents = iconEvents(text);
        LayoutCells cells = new LayoutCells(length + iconEvents.size());
        float iconBase = metrics.iconSize() * textScale;
        int nextEvent = 0;
        int i = 0;
        int previous = 0;
        while (i < length) {
            while (nextEvent < iconEvents.size() && iconEvents.get(nextEvent).index() <= i) {
                addIcon(cells, iconEvents.get(nextEvent++), styles, items, iconSlots, iconBase);
            }
            int codePoint = content.codePointAt(i);
            int units = Character.charCount(codePoint);
            if (codePoint == '\n') {
                cells.add(LayoutCells.NEWLINE, 0f, 0f, i);
            } else if (codePoint != '\r') {
                float scale = styles.scales[i] * textScale;
                TbId font = fonts.get(styles.fonts[i]);
                boolean bold = GlyphFlags.has(styles.flags[i], GlyphFlags.BOLD);
                byte kind = codePoint == ' ' || codePoint == '\t' ? LayoutCells.SPACE : LayoutCells.GLYPH;
                cells.add(kind, metrics.advance(codePoint, font, bold) * scale, metrics.lineHeight(font) * scale,
                        metrics.extents(font), scale, i);
                if (kind == LayoutCells.GLYPH && LineBreakRules.breaksBetween(previous, codePoint)) {
                    cells.breakBeforeLast();
                }
                previous = codePoint;
            }
            i += units;
        }
        while (nextEvent < iconEvents.size()) {
            addIcon(cells, iconEvents.get(nextEvent++), styles, items, iconSlots, iconBase);
        }
        return cells;
    }

    private static List<Event> iconEvents(StyledText text) {
        List<Event> result = new ArrayList<>();
        for (Event event : text.events()) {
            if (ITEM_EVENT.equals(event.tag()) && itemId(event) != null) {
                result.add(event);
            }
        }
        result.sort(Comparator.comparingInt(Event::index));
        return result;
    }

    private static TbId itemId(Event event) {
        return event.value() == null ? null : TbId.tryParse(event.value().trim(), ITEM_NAMESPACE);
    }

    private static void addIcon(LayoutCells cells, Event event, GlyphStyleTable styles, IdTable items,
            List<int[]> iconSlots, float iconBase) {
        int charIndex = event.index();
        float size = iconBase * styles.scaleAt(charIndex);
        int slot = iconSlots.size();
        iconSlots.add(new int[] {items.intern(itemId(event)), charIndex});
        cells.add(LayoutCells.ICON, size, size, slot);
    }

    private static TextLayout position(StyledText text, LayoutOptions options, GlyphMetrics metrics,
            GlyphStyleTable styles, IdTable fonts, IdTable items, List<int[]> iconSlots, LayoutCells cells,
            LineBreaker lines) {
        int lineCount = lines.lineCount();
        FontExtents base = metrics.extents(options.defaultFont());
        float emptyLineHeight = (metrics.lineHeight(options.defaultFont()) + base.above() + base.below()) * options.textScale();
        float[] lineHeights = new float[lineCount];
        float[] lineBelow = new float[lineCount];
        int glyphCount = 0;
        int iconCount = 0;
        for (int c = 0; c < cells.count; c++) {
            int line = lines.lineOf[c];
            if (line == LineBreaker.DROPPED) {
                continue;
            }
            lineHeights[line] = Math.max(lineHeights[line], cells.heights[c] + cells.above[c]);
            lineBelow[line] = Math.max(lineBelow[line], cells.below[c]);
            if (cells.kinds[c] == LayoutCells.ICON) {
                iconCount++;
            } else {
                glyphCount++;
            }
        }
        float[] lineTops = new float[lineCount];
        float[] lineOffsets = new float[lineCount];
        float top = 0f;
        float width = 0f;
        for (int l = 0; l < lineCount; l++) {
            if (lineHeights[l] <= 0f) {
                lineHeights[l] = emptyLineHeight;
            }
            lineHeights[l] += lineBelow[l];
            lineTops[l] = top;
            top += lineHeights[l] + options.lineSpacing();
            width = Math.max(width, lines.lineWidth(l));
        }
        float height = lineCount == 0 ? 0f : top - options.lineSpacing();
        float alignWidth = options.wraps() ? options.maxWidth() : width;
        for (int l = 0; l < lineCount; l++) {
            lineOffsets[l] = options.alignment() == Alignment.CENTER ? (alignWidth - lines.lineWidth(l)) * 0.5f : 0f;
        }
        GlyphColumns glyphs = new GlyphColumns(glyphCount);
        IconColumns icons = new IconColumns(iconCount);
        int g = 0;
        int ic = 0;
        String content = text.text();
        for (int c = 0; c < cells.count; c++) {
            int line = lines.lineOf[c];
            if (line == LineBreaker.DROPPED) {
                continue;
            }
            float x = lineOffsets[line] + lines.xOf[c];
            float y = lineTops[line] + lineHeights[line] - lineBelow[line] - cells.heights[c];
            if (cells.kinds[c] == LayoutCells.ICON) {
                int[] slot = iconSlots.get(cells.sources[c]);
                icons.items[ic] = slot[0];
                icons.charIndices[ic] = slot[1];
                icons.x[ic] = x;
                icons.y[ic] = y;
                icons.sizes[ic] = cells.advances[c];
                ic++;
            } else {
                writeGlyph(glyphs, g++, content, cells, c, x, y, styles, options.textScale());
            }
        }
        return new TextLayout(content.length(), fonts.snapshot(), items.snapshot(), glyphs, icons, lineCount, width,
                height);
    }

    private static void writeGlyph(GlyphColumns glyphs, int g, String content, LayoutCells cells, int c, float x,
            float y, GlyphStyleTable styles, float textScale) {
        int charIndex = cells.sources[c];
        glyphs.codePoints[g] = content.codePointAt(charIndex);
        glyphs.charIndices[g] = charIndex;
        glyphs.x[g] = x;
        glyphs.y[g] = y;
        glyphs.advances[g] = cells.advances[c];
        glyphs.heights[g] = cells.heights[c];
        glyphs.scales[g] = styles.scales[charIndex] * textScale;
        glyphs.colors[g] = styles.colors[charIndex];
        glyphs.fonts[g] = styles.fonts[charIndex];
        glyphs.flags[g] = styles.flags[charIndex];
        glyphs.shake[g] = styles.shake[charIndex];
        glyphs.shakeSpeed[g] = styles.shakeSpeed[charIndex];
        glyphs.waveAmplitude[g] = styles.waveAmplitude[charIndex];
        glyphs.waveSpeed[g] = styles.waveSpeed[charIndex];
        glyphs.rainbowSpeed[g] = styles.rainbowSpeed[charIndex];
        glyphs.effects[g] = styles.effects[charIndex];
        glyphs.whitespace[g] = cells.kinds[c] == LayoutCells.SPACE;
    }
}
