package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.util.SmallCache;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class McIds {
    private static final int CACHED = 2_048;
    private static final SmallCache<TbId, ResourceLocation> TO_MC = new SmallCache<>(CACHED, id -> ResourceLocation.fromNamespaceAndPath(id.namespace(), id.path()));
    private static final SmallCache<ResourceLocation, TbId> FROM_MC = new SmallCache<>(CACHED, location -> TbId.of(location.getNamespace(), location.getPath()));
    private static final SmallCache<String, Optional<ResourceLocation>> PARSED = new SmallCache<>(CACHED, value -> Optional.ofNullable(ResourceLocation.tryParse(value)));
    private static final SmallCache<String, Optional<TbId>> PARSED_IDS =
            new SmallCache<>(CACHED, value -> Optional.ofNullable(TbId.tryParse(value, TbId.DEFAULT_NAMESPACE)));

    private McIds() {}

    public static ResourceLocation toMc(TbId id) {
        return TO_MC.get(id);
    }

    public static TbId fromMc(ResourceLocation location) {
        return FROM_MC.get(location);
    }

    public static TbId dimension(Level level) {
        return fromMc(level.dimension().location());
    }

    public static ResourceLocation parse(String value) {
        return value == null || value.isEmpty() ? null : PARSED.get(value).orElse(null);
    }

    public static TbId parseId(String value) {
        return value == null || value.isEmpty() ? null : PARSED_IDS.get(value).orElse(null);
    }
}
