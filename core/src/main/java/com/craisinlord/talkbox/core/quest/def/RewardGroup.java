package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.content.TextSource;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RewardGroup(String key, TextSource title, List<RewardOption> options) {
    public RewardGroup {
        Objects.requireNonNull(key, "key");
        title = title == null ? TextSource.EMPTY : title;
        options = List.copyOf(options);
        if (options.isEmpty()) {
            throw new IllegalArgumentException("a reward group needs at least one option");
        }
    }

    public Optional<RewardOption> option(String optionKey) {
        return options.stream().filter(o -> o.key().equals(optionKey)).findFirst();
    }
}
