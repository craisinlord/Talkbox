package com.craisinlord.talkbox.core.bark.client;

import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.present.draw.DialogueFrameRenderer;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.Objects;

public record BarkFrame(
        NpcHandle npc,
        TextLayout layout,
        int revealedCount,
        int timeMs,
        RevealTimes revealTimes,
        float alpha,
        float scale,
        float bubbleWidth,
        float bubbleHeight,
        float padding,
        ThemeDefinition theme,
        int textColor,
        float backgroundOpacity,
        String mood,
        int styleFlags,
        boolean typingComplete,
        boolean reduceMotion,
        long seed) {
    public BarkFrame {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(layout, "layout");
        Objects.requireNonNull(revealTimes, "revealTimes");
        Objects.requireNonNull(theme, "theme");
    }

    public float textX() {
        return padding;
    }

    public float textY() {
        return padding;
    }

    public void fill(DrawList out, AccessibilitySettings accessibility) {
        AccessibilitySettings settings = accessibility == null ? AccessibilitySettings.DEFAULT : accessibility;
        if (reduceMotion) {
            settings = settings.withReduceMotion(true);
        }
        FrameOptions options = new FrameOptions(settings, seed, 0, alpha);
        DialogueFrameRenderer.fill(out, layout, revealedCount, timeMs, revealTimes, options);
    }
}
