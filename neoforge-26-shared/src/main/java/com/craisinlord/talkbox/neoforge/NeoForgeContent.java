package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import com.craisinlord.talkbox.mc.criterion.TalkboxCriteria;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.craisinlord.talkbox.mc.registry.TalkboxContent;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class NeoForgeContent {
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Talkbox.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Talkbox.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Talkbox.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Talkbox.MOD_ID);

    private static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> WAND_NPC_COMPONENT =
            COMPONENTS.register(TalkboxContent.WAND_NPC_COMPONENT, TalkboxContent::newWandNpcComponent);
    private static final DeferredHolder<EntityType<?>, EntityType<TalkboxNpcEntity>> NPC_ENTITY =
            ENTITY_TYPES.register(TalkboxContent.NPC_ENTITY, TalkboxContent::buildNpcEntityType);
    private static final DeferredHolder<Item, TalkboxWandItem> WAND =
            ITEMS.registerItem(TalkboxContent.WAND_ITEM, TalkboxContent::newWand);
    private static final DeferredHolder<Item, SpawnEggItem> NPC_SPAWN_EGG = ITEMS.registerItem(TalkboxContent.NPC_SPAWN_EGG,
            properties -> TalkboxContent.newSpawnEgg(properties, NPC_ENTITY.get()));
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<String>> BINDING = ATTACHMENTS.register(
            TalkboxContent.NPC_BINDING_ATTACHMENT,
            () -> AttachmentType.builder(() -> "").serialize(TalkboxContent.bindingMapCodec(), value -> !value.isEmpty()).build());

    private NeoForgeContent() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ENTITY_TYPES.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        var criteria = DeferredRegister.create(Registries.TRIGGER_TYPE, Talkbox.MOD_ID);
        TalkboxCriteria.forEach((path, trigger) -> criteria.register(path, trigger));
        criteria.register(modBus);
        modBus.addListener(NeoForgeContent::createAttributes);
        modBus.addListener(NeoForgeContent::addCreativeItems);
        TalkboxObjects.bind(NPC_ENTITY::get, WAND::get, NPC_SPAWN_EGG::get, WAND_NPC_COMPONENT::get);
    }

    public static NpcBindingStore bindingStore() {
        return new NpcBindingStore() {
            @Override
            public Optional<String> read(LivingEntity entity) {
                if (!entity.hasData(BINDING)) {
                    return Optional.empty();
                }
                String value = entity.getData(BINDING);
                return value.isEmpty() ? Optional.empty() : Optional.of(value);
            }

            @Override
            public void write(LivingEntity entity, String npcId) {
                entity.setData(BINDING, npcId);
            }

            @Override
            public void remove(LivingEntity entity) {
                entity.removeData(BINDING);
            }
        };
    }

    private static void createAttributes(EntityAttributeCreationEvent event) {
        event.put(NPC_ENTITY.get(), TalkboxContent.npcAttributes().build());
    }

    private static void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(NPC_SPAWN_EGG.get());
        }
        if (event.getTabKey() == CreativeModeTabs.OP_BLOCKS && event.hasPermissions()) {
            event.accept(WAND.get());
        }
    }
}
