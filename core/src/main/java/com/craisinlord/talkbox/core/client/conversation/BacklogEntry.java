package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record BacklogEntry(TbId speakerId, String speakerName, int nameColor, String text, boolean playerReply) {
    public BacklogEntry {
        speakerName = speakerName == null ? "" : speakerName;
        Objects.requireNonNull(text, "text");
    }
}
