package com.craisinlord.talkbox.core.server.hooks;

import java.util.Objects;
import java.util.UUID;

public record CommandActor(UUID playerOrNull, String name, int permissionLevel) {
    public CommandActor {
        Objects.requireNonNull(name, "name");
    }

    public boolean isPlayer() {
        return playerOrNull != null;
    }
}
