package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class McIds {
    private McIds() {}

    public static ResourceLocation talkbox(String path) {
        return ResourceLocation.fromNamespaceAndPath(Talkbox.MOD_ID, path);
    }

    public static ResourceLocation toLocation(TbId id) {
        return ResourceLocation.fromNamespaceAndPath(id.namespace(), id.path());
    }

    public static TbId fromLocation(ResourceLocation location) {
        return TbId.of(location.getNamespace(), location.getPath());
    }

    public static TbId dimension(Level level) {
        return dimension(level.dimension());
    }

    public static TbId dimension(ResourceKey<Level> key) {
        return fromLocation(key.location());
    }

    public static <T> ResourceKey<T> key(ResourceKey<? extends Registry<T>> registry, TbId id) {
        return ResourceKey.create(registry, toLocation(id));
    }

    public static Optional<TbId> parse(String text, String defaultNamespace) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(TbId.tryParse(text.trim(), defaultNamespace));
    }
}
