package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public final class McIds {
    private McIds() {}

    public static Identifier talkbox(String path) {
        return Identifier.fromNamespaceAndPath(Talkbox.MOD_ID, path);
    }

    public static Identifier toLocation(TbId id) {
        return Identifier.fromNamespaceAndPath(id.namespace(), id.path());
    }

    public static TbId fromLocation(Identifier location) {
        return TbId.of(location.getNamespace(), location.getPath());
    }

    public static TbId dimension(Level level) {
        return dimension(level.dimension());
    }

    public static TbId dimension(ResourceKey<Level> key) {
        return fromLocation(key.identifier());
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
