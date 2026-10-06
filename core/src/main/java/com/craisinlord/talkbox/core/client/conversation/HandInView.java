package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record HandInView(String prompt, TbId item, boolean tag, int count) {
    public HandInView {
        Objects.requireNonNull(prompt, "prompt");
        Objects.requireNonNull(item, "item");
    }
}
