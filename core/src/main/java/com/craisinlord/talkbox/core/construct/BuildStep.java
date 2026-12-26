package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.List;
import java.util.Objects;

public record BuildStep(String id, int percent, List<ItemTake> needs) {
    public static final String ONLY = "build";
    public static final List<BuildStep> WHOLE = List.of(new BuildStep(ONLY, 100, List.of()));

    public BuildStep {
        Objects.requireNonNull(id, "id");
        needs = List.copyOf(needs);
        if (percent < 1 || percent > 100) {
            throw new IllegalArgumentException("percent must be from 1 to 100");
        }
    }
}
