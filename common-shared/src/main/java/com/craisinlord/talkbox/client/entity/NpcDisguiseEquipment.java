package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.platform.McTbLog;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

final class NpcDisguiseEquipment {
    private static final EquipmentSlot[] SLOTS = {
        EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final TbLog log = new McTbLog();
    private final Map<Integer, Map<EquipmentSlot, ItemStack>> shown = new HashMap<>();
    private final Set<EntityType<?>> unsupported = new HashSet<>();

    void copy(TalkboxNpcEntity npc, LivingEntity dummy) {
        if (unsupported.contains(dummy.getType())) {
            return;
        }
        Map<EquipmentSlot, ItemStack> worn = shown.computeIfAbsent(npc.getId(), id -> new EnumMap<>(EquipmentSlot.class));
        try {
            for (EquipmentSlot slot : SLOTS) {
                ItemStack next = npc.getItemBySlot(slot);
                if (!ItemStack.matches(worn.getOrDefault(slot, ItemStack.EMPTY), next)) {
                    worn.put(slot, next.copy());
                    dummy.setItemSlot(slot, next.copy());
                }
            }
        } catch (RuntimeException | LinkageError e) {
            unsupported.add(dummy.getType());
            log.error("Could not show equipment on a disguise of type " + EntityType.getKey(dummy.getType()), e);
        }
    }

    void forget(int npc) {
        shown.remove(npc);
    }

    void clear() {
        shown.clear();
        unsupported.clear();
    }
}
