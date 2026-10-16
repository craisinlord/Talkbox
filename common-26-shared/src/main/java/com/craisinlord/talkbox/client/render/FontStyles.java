package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.draw.GlyphFlags;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

public final class FontStyles {
    private static final int VARIANTS = 4;
    private static final int BOLD_BIT = 1;
    private static final int ITALIC_BIT = 2;

    private final Map<TbId, Style[]> byFont = new HashMap<>();
    private final Style[] defaults = variants(Style.EMPTY);

    public Style style(TbId font, int glyphFlags) {
        Style[] set = font == null ? defaults : byFont.computeIfAbsent(font, FontStyles::forFont);
        return set[variantIndex(glyphFlags)];
    }

    public Style style(TbId font, boolean bold) {
        return style(font, bold ? GlyphFlags.BOLD : GlyphFlags.NONE);
    }

    public void clear() {
        byFont.clear();
    }

    private static Style[] forFont(TbId font) {
        return variants(Style.EMPTY.withFont(new FontDescription.Resource(McIds.toMc(font))));
    }

    private static Style[] variants(Style base) {
        Style[] result = new Style[VARIANTS];
        for (int i = 0; i < VARIANTS; i++) {
            result[i] = base.withBold((i & BOLD_BIT) != 0).withItalic((i & ITALIC_BIT) != 0);
        }
        return result;
    }

    private static int variantIndex(int flags) {
        int index = GlyphFlags.has(flags, GlyphFlags.BOLD) ? BOLD_BIT : 0;
        return GlyphFlags.has(flags, GlyphFlags.ITALIC) ? index | ITALIC_BIT : index;
    }
}
