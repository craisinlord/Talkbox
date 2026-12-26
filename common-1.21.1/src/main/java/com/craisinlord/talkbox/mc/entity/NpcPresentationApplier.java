package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.craisinlord.talkbox.mc.server.ItemMatching;
import com.craisinlord.talkbox.mc.text.McText;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

public final class NpcPresentationApplier {
    private static final TbId PLAYER_TYPE = TbId.of("minecraft", "player");
    private static final TbId NPC_TYPE = TbId.talkbox("npc");
    static final String DRESS_SEPARATOR = "#";

    private final ItemMatching items;

    public NpcPresentationApplier(ItemMatching items) {
        this.items = items;
    }

    public void apply(Entity entity, String nameJson, String titleJson, NpcDefinition.Appearance appearance) {
        NpcDefinition.Appearance look = appearance == null ? NpcDefinition.Appearance.DEFAULT : appearance;
        if (entity instanceof TalkboxNpcEntity npc) {
            applyNpc(npc, nameJson, titleJson, look);
        } else if (entity instanceof LivingEntity living) {
            living.setCustomName(McText.parse(nameJson, living.level().registryAccess()));
            living.setCustomNameVisible(look.nameplateVisible());
        }
    }

    public void clear(Entity entity, String nameJson) {
        if (entity instanceof TalkboxNpcEntity npc) {
            applyNpc(npc, "", null, NpcDefinition.Appearance.DEFAULT);
        } else if (entity instanceof LivingEntity living && McText.parse(nameJson, living.level().registryAccess()).equals(living.getCustomName())) {
            living.setCustomName(null);
            living.setCustomNameVisible(false);
        }
    }

    private void applyNpc(TalkboxNpcEntity npc, String nameJson, String titleJson, NpcDefinition.Appearance look) {
        npc.setDisplayNameRaw(look.nameplateVisible() ? nameJson : "");
        npc.setTitleRaw(look.nameplateVisible() && titleJson != null ? titleJson : "");
        npc.setSkin(look.skin());
        npc.setSlimArms(look.slimArms());
        npc.setNpcPose(look.pose());
        npc.setShowArmor(look.showArmor());
        npc.setDisguise(disguise(look.entityType(), look.villager()));
        npc.setModel(look.model());
        applyEquipment(npc, look.equipment());
        AttributeInstance scale = npc.getAttribute(Attributes.SCALE);
        if (scale != null && scale.getBaseValue() != look.scale()) {
            scale.setBaseValue(look.scale());
        }
    }

    static String disguise(TbId type, VillagerDress dress) {
        if (type == null || type.equals(PLAYER_TYPE) || type.equals(NPC_TYPE)) {
            return "";
        }
        return dress == null ? type.toString() : type + DRESS_SEPARATOR + dress.encode();
    }

    public void showEquipment(ServerPlayer viewer, Entity entity, Map<String, ItemStackSpec> equipment) {
        if (!(entity instanceof TalkboxNpcEntity)) {
            return;
        }
        List<Pair<EquipmentSlot, ItemStack>> slots = new ArrayList<>();
        stacks(equipment).forEach((slot, stack) -> slots.add(Pair.of(slot, stack)));
        viewer.connection.send(new ClientboundSetEquipmentPacket(entity.getId(), slots));
    }

    private Map<EquipmentSlot, ItemStack> stacks(Map<String, ItemStackSpec> equipment) {
        Map<EquipmentSlot, ItemStack> stacks = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) {
                continue;
            }
            stacks.put(slot, ItemStack.EMPTY);
        }
        equipment.forEach((slotName, spec) -> {
            EquipmentSlot slot = slot(slotName);
            if (slot != null) {
                items.template(spec).ifPresent(template -> stacks.put(slot, template.copyWithCount(spec.count())));
            }
        });
        return stacks;
    }

    private void applyEquipment(TalkboxNpcEntity npc, Map<String, ItemStackSpec> equipment) {
        stacks(equipment).forEach((slot, next) -> {
            if (slot == EquipmentSlot.MAINHAND && npc.combat().keepsWeapon(next)) {
                return;
            }
            if (!ItemStack.matches(npc.getItemBySlot(slot), next)) {
                npc.setItemSlot(slot, next);
            }
        });
    }

    private static EquipmentSlot slot(String name) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getName().equals(name)) {
                return slot;
            }
        }
        return null;
    }
}
