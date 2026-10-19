package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record BarkDispatch(List<UUID> recipients, BarkPayload payload, Optional<Shown> shown) {
    public record Shown(UUID player, TbId npc, TbId set, String bark) {}

    public BarkDispatch(List<UUID> recipients, BarkPayload payload) {
        this(recipients, payload, Optional.empty());
    }

    public BarkDispatch {
        recipients = List.copyOf(recipients);
        Objects.requireNonNull(payload, "payload");
    }
}
