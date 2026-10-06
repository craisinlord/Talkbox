package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.present.layout.TextLayouter;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.text.StyledText;

final class LayoutCache {
    private TextLayout layout;
    private LayoutOptions options;
    private int builds;

    TextLayout get(StyledText text, LayoutOptions options, ColorResolver colors, GlyphMetrics metrics) {
        if (layout == null || !options.equals(this.options)) {
            layout = TextLayouter.layout(text, options, colors, metrics);
            this.options = options;
            builds++;
        }
        return layout;
    }

    TextLayout current() {
        return layout;
    }

    int builds() {
        return builds;
    }
}
