package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.List;
import java.util.Objects;

public record Line(
        String key,
        TbId speaker,
        TextSource text,
        Condition condition,
        int weight,
        List<Action> actions,
        String mood,
        TbId voiceClip,
        List<TextCue> cues) {
    public Line {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
        condition = condition == null ? Condition.ALWAYS : condition;
        actions = actions == null ? List.of() : List.copyOf(actions);
        weight = Math.max(0, weight);
        cues = cues == null ? List.of() : List.copyOf(cues);
    }

    public Line(String key, TbId speaker, TextSource text, Condition condition, int weight, List<Action> actions, String mood, TbId voiceClip) {
        this(key, speaker, text, condition, weight, actions, mood, voiceClip, List.of());
    }
}
