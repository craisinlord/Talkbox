package com.craisinlord.talkbox.core.client.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.Objects;

public final class SpeakerStyle {
    private TbId speakerId;
    private TbId defaultTheme;
    private int version;
    private SpeakerDefinition speaker;
    private ThemeDefinition theme;
    private ColorResolver colors;

    public boolean update(ClientContentStore content, TbId speakerId, TbId defaultTheme) {
        if (speaker != null && version == content.version() && Objects.equals(this.speakerId, speakerId)
                && Objects.equals(this.defaultTheme, defaultTheme)) {
            return false;
        }
        this.speakerId = speakerId;
        this.defaultTheme = defaultTheme;
        version = content.version();
        speaker = content.speaker(speakerId);
        theme = content.theme(speaker.theme(), defaultTheme);
        colors = ColorResolver.of(speaker, theme);
        return true;
    }

    public SpeakerDefinition speaker() {
        return speaker;
    }

    public ThemeDefinition theme() {
        return theme;
    }

    public ColorResolver colors() {
        return colors;
    }

    public void clear() {
        speaker = null;
    }
}
