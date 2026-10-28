package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import java.util.List;
import java.util.Objects;

public record RewardOption(String key, TextSource label, TbId icon, List<Action> actions) {
    public RewardOption {
        Objects.requireNonNull(key, "key");
        label = label == null ? TextSource.literal(key) : label;
        actions = actions == null ? List.of() : List.copyOf(actions);
    }
}
