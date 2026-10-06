package com.craisinlord.talkbox.core.state.persist;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public record StoragePaths(Path root) {
    public static final String PLAYERS_DIR = "players";
    public static final String GLOBAL_FILE = "global.json";
    public static final String WORLD_FILE = "world.json";
    private static final String JSON_SUFFIX = ".json";

    public StoragePaths {
        Objects.requireNonNull(root, "root");
    }

    public Path playersDir() {
        return root.resolve(PLAYERS_DIR);
    }

    public Path playerFile(UUID playerId) {
        return playersDir().resolve(playerId + JSON_SUFFIX);
    }

    public Path globalFile() {
        return root.resolve(GLOBAL_FILE);
    }

    public Path worldFile() {
        return root.resolve(WORLD_FILE);
    }

    public Set<UUID> storedPlayers() throws IOException {
        Path dir = playersDir();
        if (!Files.isDirectory(dir)) {
            return Set.of();
        }
        Set<UUID> ids = new TreeSet<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*" + JSON_SUFFIX)) {
            for (Path file : files) {
                parsePlayerId(file).ifPresent(ids::add);
            }
        }
        return Collections.unmodifiableSet(ids);
    }

    private static Optional<UUID> parsePlayerId(Path file) {
        String name = file.getFileName().toString();
        try {
            return Optional.of(UUID.fromString(name.substring(0, name.length() - JSON_SUFFIX.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
