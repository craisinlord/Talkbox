package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.api.TbId;

public interface GlyphMetrics {
    float advance(int codePoint, TbId font, boolean bold);

    float lineHeight(TbId font);

    float iconSize();

    default FontExtents extents(TbId font) {
        return FontExtents.NONE;
    }
}
