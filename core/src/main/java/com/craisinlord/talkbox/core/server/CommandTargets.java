package com.craisinlord.talkbox.core.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CommandTargets {
    public static final char SELECTOR = '@';
    public static final String CONFIRM = "confirm";

    private CommandTargets() {}

    public static Optional<String> offlineName(String argument) {
        String name = argument == null ? "" : argument.trim();
        if (name.length() >= 2 && (name.charAt(0) == '"' || name.charAt(0) == '\'') && name.charAt(name.length() - 1) == name.charAt(0)) {
            name = name.substring(1, name.length() - 1);
        }
        return name.isBlank() || name.charAt(0) == SELECTOR ? Optional.empty() : Optional.of(name);
    }

    public static boolean needsConfirmation(int targets, boolean confirmed) {
        return targets > 1 && !confirmed;
    }

    public static String confirmation(String what, int targets, String input) {
        String command = input == null ? "" : input.strip();
        return what + " for " + targets + " players cannot be undone. To do it, run: "
                + (command.startsWith("/") ? "" : "/") + command + " " + CONFIRM;
    }

    public static List<String> label(String player, List<String> lines, int targets) {
        if (targets < 2 || lines.isEmpty() || lines.stream().anyMatch(line -> line.contains(player))) {
            return lines;
        }
        List<String> labelled = new ArrayList<>(lines);
        labelled.set(0, player + ": " + lines.get(0));
        return labelled;
    }
}
