package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;

public record SessionCursor(TbId dialogue, String node, String line) {
    public static final SessionCursor NONE = new SessionCursor(null, null, null);

    public Optional<TbId> dialogueId() {
        return Optional.ofNullable(dialogue);
    }

    public Optional<String> nodeId() {
        return Optional.ofNullable(node);
    }

    public Optional<String> lineKey() {
        return Optional.ofNullable(line);
    }
}
