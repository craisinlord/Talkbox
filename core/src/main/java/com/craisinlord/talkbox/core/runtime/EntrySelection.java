package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.debug.SelectionTrace;
import java.util.Objects;
import java.util.Optional;

public record EntrySelection(Entry winner, SelectionTrace trace) {
    public EntrySelection {
        Objects.requireNonNull(trace, "trace");
    }

    public Optional<Entry> chosen() {
        return Optional.ofNullable(winner);
    }
}
