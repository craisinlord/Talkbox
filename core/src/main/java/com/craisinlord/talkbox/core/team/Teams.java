package com.craisinlord.talkbox.core.team;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Teams {
    public static final Teams GLOBAL = new Teams();

    public interface Provider {
        Optional<String> teamOf(UUID player);

        List<UUID> members(String team);
    }

    private volatile Provider provider;

    public void provider(Provider replacement) {
        provider = Objects.requireNonNull(replacement, "provider");
    }

    public void clear() {
        provider = null;
    }

    public Optional<String> teamOf(UUID player) {
        Provider current = provider;
        if (current == null || player == null) {
            return Optional.empty();
        }
        try {
            return current.teamOf(player).filter(team -> !team.isBlank());
        } catch (RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }

    public List<UUID> members(String team) {
        Provider current = provider;
        if (current == null || team == null) {
            return List.of();
        }
        try {
            return List.copyOf(current.members(team));
        } catch (RuntimeException | LinkageError e) {
            return List.of();
        }
    }

    public static String key(String team, String name) {
        return "#team/" + team + "/" + name;
    }

    public static String soloKey(String name) {
        return "#team//" + name;
    }
}
