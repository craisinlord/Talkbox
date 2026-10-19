package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.LineDisplay;

public record CinematicFrame(
        boolean active,
        long timeMs,
        CameraPose camera,
        int fadeColor,
        float fadeAlpha,
        int flashColor,
        float flashAlpha,
        float letterbox,
        float shakeYaw,
        float shakePitch,
        TitleCard title,
        SubtitleLine line,
        boolean hideHud,
        boolean lockPlayer,
        boolean skippable,
        float skipProgress) {

    public static final CinematicFrame INACTIVE = new CinematicFrame(false, 0, null, 0xFF000000, 0f, 0xFFFFFFFF, 0f, 0f, 0f, 0f, null, null,
            false, false, false, 0f);

    public record TitleCard(String title, String subtitle, float alpha) {}

    public record SubtitleLine(TbId speaker, String markup, String translateKey, LineDisplay display, long shownAtMs, boolean awaitingInput,
            int barrier) {}

    public boolean controlsCamera() {
        return camera != null;
    }

    public int fadeArgb() {
        return argb(fadeColor, fadeAlpha);
    }

    public int flashArgb() {
        return argb(flashColor, flashAlpha);
    }

    public static int argb(int rgb, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
