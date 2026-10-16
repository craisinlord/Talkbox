package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.util.SmallCache;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public final class McIds {
    private static final int CACHED = 2_048;
    private static final SmallCache<TbId, Identifier> TO_MC = new SmallCache<>(CACHED, id -> Identifier.fromNamespaceAndPath(id.namespace(), id.path()));
    private static final SmallCache<Identifier, TbId> FROM_MC = new SmallCache<>(CACHED, location -> TbId.of(location.getNamespace(), location.getPath()));
    private static final SmallCache<String, Optional<Identifier>> PARSED = new SmallCache<>(CACHED, value -> Optional.ofNullable(Identifier.tryParse(value)));
    private static final SmallCache<String, Optional<TbId>> PARSED_IDS =
            new SmallCache<>(CACHED, value -> Optional.ofNullable(TbId.tryParse(value, TbId.DEFAULT_NAMESPACE)));

    private McIds() {}

    public static Identifier toMc(TbId id) {
        return TO_MC.get(id);
    }

    public static TbId fromMc(Identifier location) {
        return FROM_MC.get(location);
    }

    public static TbId dimension(Level level) {
        return fromMc(level.dimension().identifier());
    }

    public static Identifier parse(String value) {
        return value == null || value.isEmpty() ? null : PARSED.get(value).orElse(null);
    }

    public static TbId parseId(String value) {
        return value == null || value.isEmpty() ? null : PARSED_IDS.get(value).orElse(null);
    }
}
