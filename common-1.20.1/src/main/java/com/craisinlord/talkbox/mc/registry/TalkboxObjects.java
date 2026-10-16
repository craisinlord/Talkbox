package com.craisinlord.talkbox.mc.registry;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

public final class TalkboxObjects {
    private static Supplier<EntityType<TalkboxNpcEntity>> npcEntityType;
    private static Supplier<? extends Item> wandItem;
    private static Supplier<? extends Item> npcSpawnEgg;

    private TalkboxObjects() {}

    public static synchronized void bind(
            Supplier<EntityType<TalkboxNpcEntity>> npcEntityType,
            Supplier<? extends Item> wandItem,
            Supplier<? extends Item> npcSpawnEgg) {
        if (TalkboxObjects.npcEntityType != null) {
            throw new IllegalStateException("Talkbox objects are already bound");
        }
        TalkboxObjects.npcEntityType = Objects.requireNonNull(npcEntityType, "npcEntityType");
        TalkboxObjects.wandItem = Objects.requireNonNull(wandItem, "wandItem");
        TalkboxObjects.npcSpawnEgg = Objects.requireNonNull(npcSpawnEgg, "npcSpawnEgg");
    }

    public static EntityType<TalkboxNpcEntity> npcEntityType() {
        return require(npcEntityType).get();
    }

    public static Item wandItem() {
        return require(wandItem).get();
    }

    public static Item npcSpawnEgg() {
        return require(npcSpawnEgg).get();
    }

    private static <T> T require(T value) {
        if (value == null) {
            throw new IllegalStateException("Talkbox objects are not bound; the loader entrypoint must register them first");
        }
        return value;
    }
}
