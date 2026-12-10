package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record PetSpec(TbId entity, String nbt, double distance, boolean invulnerable) {
    public static final double DEFAULT_DISTANCE = 3.0;
    public static final double MAX_DISTANCE = 16.0;

    public PetSpec {
        Objects.requireNonNull(entity, "entity");
        nbt = nbt == null || nbt.isBlank() ? null : nbt;
        distance = distance > 0 ? Math.min(distance, MAX_DISTANCE) : DEFAULT_DISTANCE;
    }

    public static PetSpec of(TbId entity) {
        return new PetSpec(entity, null, DEFAULT_DISTANCE, true);
    }
}
