package com.craisinlord.talkbox.mc.binding;

import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;

public interface NpcBindingStore {
    Optional<String> read(LivingEntity entity);

    void write(LivingEntity entity, String npcId);

    void remove(LivingEntity entity);
}
