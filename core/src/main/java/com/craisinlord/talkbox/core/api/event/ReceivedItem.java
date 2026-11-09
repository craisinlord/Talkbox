package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record ReceivedItem(TbId item, int count, String nameKeyOrText) {
    public ReceivedItem {
        Objects.requireNonNull(item, "item");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
        nameKeyOrText = nameKeyOrText == null || nameKeyOrText.isBlank() ? null : nameKeyOrText;
    }

    public static ReceivedItem of(TbId item, int count) {
        return new ReceivedItem(item, count, null);
    }
}
