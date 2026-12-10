package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record MountSpec(TbId entity, String nbt, boolean invulnerable, boolean tame) {
    public MountSpec {
        Objects.requireNonNull(entity, "entity");
        nbt = nbt == null || nbt.isBlank() ? null : nbt;
    }

    public static MountSpec of(TbId entity) {
        return new MountSpec(entity, null, true, true);
    }
}
