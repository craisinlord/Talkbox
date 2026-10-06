package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record SpeakerPresentation(TbId speakerId, String name, int nameColor, TbId portrait, boolean livePortrait,
        boolean facePortrait, String mood) {
    public SpeakerPresentation {
        Objects.requireNonNull(speakerId, "speakerId");
        name = name == null ? "" : name;
    }

    public boolean hasPortrait() {
        return portrait != null || livePortrait || facePortrait;
    }

    SpeakerPresentation withMood(String newMood, TbId newPortrait) {
        return new SpeakerPresentation(speakerId, name, nameColor, newPortrait, livePortrait, facePortrait, newMood);
    }
}
