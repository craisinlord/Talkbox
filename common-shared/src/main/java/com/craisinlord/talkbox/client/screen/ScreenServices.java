package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.HudVisibility;
import com.craisinlord.talkbox.client.input.TalkboxKeyMappings;
import com.craisinlord.talkbox.client.render.FontStyles;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import java.util.function.BooleanSupplier;

public record ScreenServices(
        FontStyles styles,
        GlyphMetrics metrics,
        TalkboxKeyMappings keys,
        HudVisibility hud,
        BooleanSupplier pauseRequested) {}
