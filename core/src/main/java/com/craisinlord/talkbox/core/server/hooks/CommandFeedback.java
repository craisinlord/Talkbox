package com.craisinlord.talkbox.core.server.hooks;

import java.util.List;

public record CommandFeedback(boolean success, List<String> lines) {
    public CommandFeedback {
        lines = List.copyOf(lines);
    }

    public static CommandFeedback ok(String... lines) {
        return new CommandFeedback(true, List.of(lines));
    }

    public static CommandFeedback error(String... lines) {
        return new CommandFeedback(false, List.of(lines));
    }
}
