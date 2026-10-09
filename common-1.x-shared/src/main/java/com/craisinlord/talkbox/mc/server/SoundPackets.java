package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.McIds;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class SoundPackets {
    private SoundPackets() {}

    public static Holder<SoundEvent> holder(TbId sound) {
        ResourceLocation id = McIds.toLocation(sound);
        return BuiltInRegistries.SOUND_EVENT
                .getHolder(ResourceKey.create(Registries.SOUND_EVENT, id))
                .<Holder<SoundEvent>>map(reference -> reference)
                .orElseGet(() -> Holder.direct(SoundEvent.createVariableRangeEvent(id)));
    }
}
