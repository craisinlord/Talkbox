package com.craisinlord.talkbox.core.server;

import java.util.ArrayList;
import java.util.List;

public record RunningContent(Counts conversations, Counts trades, Counts sequences) {
    public static final RunningContent NONE = new RunningContent(Counts.NONE, Counts.NONE, Counts.NONE);

    public record Counts(int kept, int refreshed, int ended) {
        public static final Counts NONE = new Counts(0, 0, 0);

        public int total() {
            return kept + refreshed + ended;
        }

        Counts outOf(int before) {
            return new Counts(kept, refreshed, Math.max(0, before - kept - refreshed));
        }

        private void describe(String what, List<String> lines) {
            if (total() > 0) {
                lines.add(what + ": " + kept + " kept, " + refreshed + " refreshed, " + ended + " ended");
            }
        }
    }

    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        conversations.describe("Open conversations", lines);
        trades.describe("Open trades", lines);
        sequences.describe("Running cutscenes", lines);
        return lines;
    }
}
