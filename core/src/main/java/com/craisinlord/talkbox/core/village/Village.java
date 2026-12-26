package com.craisinlord.talkbox.core.village;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;

public record Village(TbId structure, TbId dimension, int chunkX, int chunkZ) {
    private static final String VARIABLE_PREFIX = "#village/";

    public Village {
        Objects.requireNonNull(structure, "structure");
        Objects.requireNonNull(dimension, "dimension");
    }

    public String key() {
        return structure + "@" + dimension + "@" + chunkX + "," + chunkZ;
    }

    public String variable(String name) {
        return VARIABLE_PREFIX + key() + "/" + name;
    }

    public static Optional<Village> parse(String key) {
        String[] parts = key == null ? new String[0] : key.split("@");
        String[] chunk = parts.length == 3 ? parts[2].split(",") : new String[0];
        if (chunk.length != 2) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Village(TbId.parse(parts[0]), TbId.parse(parts[1]), Integer.parseInt(chunk[0]), Integer.parseInt(chunk[1])));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return structure + " at " + (chunkX * 16 + 8) + ", " + (chunkZ * 16 + 8) + " in " + dimension;
    }
}
