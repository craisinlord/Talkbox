package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.client.render.FontStyles;
import com.craisinlord.talkbox.client.render.GlyphRun;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.layout.FontExtents;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

public final class McGlyphMetrics implements GlyphMetrics {
    private final FontStyles styles;
    private final GlyphRun probe = new GlyphRun();
    private Function<TbId, FontExtents> fonts = font -> FontExtents.NONE;

    public McGlyphMetrics(FontStyles styles) {
        this.styles = styles;
    }

    public void bindFonts(Function<TbId, FontExtents> source) {
        fonts = source;
    }

    @Override
    public FontExtents extents(TbId font) {
        return fonts.apply(font);
    }

    @Override
    public float advance(int codePoint, TbId font, boolean bold) {
        return font().getSplitter().stringWidth(probe.ofCodePoint(codePoint, styles.style(font, bold)));
    }

    @Override
    public float lineHeight(TbId font) {
        return font().lineHeight;
    }

    @Override
    public float iconSize() {
        return font().lineHeight;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }
}
