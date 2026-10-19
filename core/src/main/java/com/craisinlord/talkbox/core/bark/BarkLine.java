package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;

public record BarkLine(String key, TextSource text, String mood, TbId voiceClip, int weight, Condition condition) {
    public BarkLine {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
        mood = mood == null || mood.isEmpty() ? null : mood;
        weight = Math.max(0, weight);
        condition = condition == null ? Condition.ALWAYS : condition;
    }

    public static BarkLine of(String key, String text) {
        return new BarkLine(key, TextSource.literal(text), null, null, 1, Condition.ALWAYS);
    }
}
