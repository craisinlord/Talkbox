package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.mc.criterion.TalkboxCriteria;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.craisinlord.talkbox.mc.registry.TalkboxContent;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.SpawnEggItem;

public final class FabricContent {
    private final EntityType<TalkboxNpcEntity> npcEntityType;
    private final TalkboxWandItem wand;
    private final SpawnEggItem spawnEgg;
    private final DataComponentType<String> wandNpcComponent;
    private final AttachmentType<String> bindingAttachment;

    private FabricContent() {
        wandNpcComponent = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                TalkboxContent.id(TalkboxContent.WAND_NPC_COMPONENT), TalkboxContent.newWandNpcComponent());
        npcEntityType = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                TalkboxContent.id(TalkboxContent.NPC_ENTITY), TalkboxContent.buildNpcEntityType());
        wand = Registry.register(BuiltInRegistries.ITEM, TalkboxContent.id(TalkboxContent.WAND_ITEM), TalkboxContent.newWand(TalkboxContent.itemProperties(TalkboxContent.WAND_ITEM)));
        spawnEgg = Registry.register(BuiltInRegistries.ITEM, TalkboxContent.id(TalkboxContent.NPC_SPAWN_EGG),
                TalkboxContent.newSpawnEgg(TalkboxContent.itemProperties(TalkboxContent.NPC_SPAWN_EGG), npcEntityType));
        bindingAttachment = AttachmentRegistry.<String>builder()
                .persistent(TalkboxContent.bindingCodec())
                .buildAndRegister(TalkboxContent.id(TalkboxContent.NPC_BINDING_ATTACHMENT));
        TalkboxCriteria.forEach((path, trigger) -> Registry.register(BuiltInRegistries.TRIGGER_TYPES, TalkboxContent.id(path), trigger.get()));
        FabricDefaultAttributeRegistry.register(npcEntityType, TalkboxContent.npcAttributes());
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> entries.accept(spawnEgg));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.OP_BLOCKS).register(entries -> {
            if (entries.shouldShowOpRestrictedItems()) {
                entries.accept(wand);
            }
        });
        TalkboxObjects.bind(() -> npcEntityType, () -> wand, () -> spawnEgg, () -> wandNpcComponent);
    }

    public static FabricContent register() {
        return new FabricContent();
    }

    public AttachmentType<String> bindingAttachment() {
        return bindingAttachment;
    }
}
