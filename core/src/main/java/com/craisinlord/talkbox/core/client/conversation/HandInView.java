package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;

public record HandInView(String prompt, List<Entry> items) {
    public HandInView {
        Objects.requireNonNull(prompt, "prompt");
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
    }

    public HandInView(String prompt, TbId item, boolean tag, int count) {
        this(prompt, List.of(new Entry(item, tag, count)));
    }

    public int totalCount() {
        long total = 0;
        for (Entry entry : items) {
            total += entry.count();
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    public record Entry(TbId item, boolean tag, int count, int stored) {
        public Entry {
            Objects.requireNonNull(item, "item");
        }

        public Entry(TbId item, boolean tag, int count) {
            this(item, tag, count, 0);
        }
    }
}
