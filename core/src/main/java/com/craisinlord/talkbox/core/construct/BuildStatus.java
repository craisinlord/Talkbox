package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public record BuildStatus(State state, int percent, String step, List<String> finished, List<ItemTake> missing) {
    public enum State {
        NOT_STARTED,
        NEEDS_ITEMS,
        BUILDING,
        BLOCKED,
        DONE;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<State> byName(String name) {
            for (State state : values()) {
                if (state.serializedName().equals(name)) {
                    return Optional.of(state);
                }
            }
            return Optional.empty();
        }
    }

    public static final BuildStatus NOT_STARTED = new BuildStatus(State.NOT_STARTED, 0, "", List.of(), List.of());

    public BuildStatus {
        finished = List.copyOf(finished);
        missing = List.copyOf(missing);
    }

    public int missingItems() {
        return missing.stream().mapToInt(ItemTake::count).sum();
    }
}
