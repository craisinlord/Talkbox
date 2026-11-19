package com.craisinlord.talkbox.client.sound;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

public final class PositionalSoundInstance extends DirectSoundInstance {
    public PositionalSoundInstance(ResourceLocation location, SoundSource source, float volume, float pitch, double x, double y,
            double z) {
        super(location, source, volume, pitch, false, false);
        this.relative = false;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
