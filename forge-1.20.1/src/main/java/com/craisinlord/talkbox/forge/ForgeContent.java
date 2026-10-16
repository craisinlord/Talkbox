package com.craisinlord.talkbox.forge;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import com.craisinlord.talkbox.mc.criterion.TalkboxCriteria;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.craisinlord.talkbox.mc.registry.TalkboxContent;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.Optional;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ForgeContent {
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Talkbox.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Talkbox.MOD_ID);

    private static final RegistryObject<EntityType<TalkboxNpcEntity>> NPC_ENTITY =
            ENTITY_TYPES.register(TalkboxContent.NPC_ENTITY, TalkboxContent::buildNpcEntityType);
    private static final RegistryObject<TalkboxWandItem> WAND =
            ITEMS.register(TalkboxContent.WAND_ITEM, TalkboxContent::newWand);
    private static final RegistryObject<ForgeSpawnEggItem> NPC_SPAWN_EGG = ITEMS.register(TalkboxContent.NPC_SPAWN_EGG,
            () -> new ForgeSpawnEggItem(NPC_ENTITY, TalkboxContent.SPAWN_EGG_PRIMARY, TalkboxContent.SPAWN_EGG_SECONDARY,
                    TalkboxContent.spawnEggProperties()));

    private ForgeContent() {}

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(ForgeContent::createAttributes);
        modBus.addListener(ForgeContent::addCreativeItems);
        TalkboxObjects.bind(NPC_ENTITY, WAND, NPC_SPAWN_EGG);
    }

    public static void registerCriteria() {
        TalkboxCriteria.forEach((path, trigger) -> CriteriaTriggers.register(trigger.get()));
    }

    public static NpcBindingStore bindingStore() {
        return new NpcBindingStore() {
            @Override
            public Optional<String> read(LivingEntity entity) {
                CompoundTag data = entity.getPersistentData();
                if (!data.contains(TalkboxContent.NPC_BINDING_TAG, Tag.TAG_STRING)) {
                    return Optional.empty();
                }
                String value = data.getString(TalkboxContent.NPC_BINDING_TAG);
                return value.isEmpty() ? Optional.empty() : Optional.of(value);
            }

            @Override
            public void write(LivingEntity entity, String npcId) {
                entity.getPersistentData().putString(TalkboxContent.NPC_BINDING_TAG, npcId);
            }

            @Override
            public void remove(LivingEntity entity) {
                entity.getPersistentData().remove(TalkboxContent.NPC_BINDING_TAG);
            }
        };
    }

    private static void createAttributes(EntityAttributeCreationEvent event) {
        event.put(NPC_ENTITY.get(), TalkboxContent.npcAttributes().build());
    }

    private static void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(NPC_SPAWN_EGG);
        }
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) {
            event.accept(WAND);
        }
    }
}
