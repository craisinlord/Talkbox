package com.craisinlord.talkbox.mc.registry;

import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public final class TalkboxContent {
    public static final String NPC_ENTITY = "npc";
    public static final String WAND_ITEM = "wand";
    public static final String NPC_SPAWN_EGG = "npc_spawn_egg";
    public static final String WAND_NPC_COMPONENT = "wand_npc";
    public static final String NPC_BINDING_ATTACHMENT = "npc_binding";

    public static final int SPAWN_EGG_PRIMARY = 0x3B6EA5;
    public static final int SPAWN_EGG_SECONDARY = 0xF2D16B;

    private static final float NPC_WIDTH = 0.6F;
    private static final float NPC_HEIGHT = 1.8F;
    private static final float NPC_EYE_HEIGHT = 1.62F;
    private static final int NPC_TRACKING_RANGE = 10;
    private static final double NPC_MAX_HEALTH = 20.0;
    private static final double NPC_MOVEMENT_SPEED = 0.3;
    private static final double NPC_FOLLOW_RANGE = 32.0;
    private static final int MAX_NPC_ID_BYTES = 512;

    private TalkboxContent() {}

    public static ResourceLocation id(String path) {
        return McIds.talkbox(path);
    }

    public static EntityType<TalkboxNpcEntity> buildNpcEntityType() {
        return EntityType.Builder.<TalkboxNpcEntity>of(TalkboxNpcEntity::new, MobCategory.MISC)
                .sized(NPC_WIDTH, NPC_HEIGHT)
                .eyeHeight(NPC_EYE_HEIGHT)
                .clientTrackingRange(NPC_TRACKING_RANGE)
                .build(id(NPC_ENTITY).toString());
    }

    public static AttributeSupplier.Builder npcAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, NPC_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, NPC_MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, NPC_FOLLOW_RANGE);
    }

    public static TalkboxWandItem newWand() {
        return new TalkboxWandItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    public static Item.Properties spawnEggProperties() {
        return new Item.Properties();
    }

    public static DataComponentType<String> newWandNpcComponent() {
        return DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.stringUtf8(MAX_NPC_ID_BYTES))
                .build();
    }

    public static Codec<String> bindingCodec() {
        return Codec.STRING;
    }
}
