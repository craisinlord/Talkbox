package com.craisinlord.talkbox.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

public class DirectSoundInstance extends AbstractSoundInstance {
    public static final int ATTENUATION_DISTANCE = 16;
    public static final int WEIGHT = 1;

    private final boolean stream;

    public DirectSoundInstance(Identifier location, SoundSource source, float volume, float pitch, boolean stream,
            boolean looping) {
        super(location, source, SoundInstance.createUnseededRandom());
        this.volume = volume;
        this.pitch = pitch;
        this.stream = stream;
        this.looping = looping;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.x = 0.0;
        this.y = 0.0;
        this.z = 0.0;
    }

    @Override
    public boolean resolveAndSelectSound(SoundManager manager) {
        WeighedSoundEvents registered = manager.getSoundEvent(identifier);
        if (registered != null) {
            sound = registered.getSound(random);
            soundEvent = registered;
            return sound != null;
        }
        Sound file = new Sound(identifier, ConstantFloat.of(1f), ConstantFloat.of(1f), WEIGHT, Sound.Type.FILE, stream,
                false, ATTENUATION_DISTANCE);
        if (Minecraft.getInstance().getResourceManager().getResource(file.getPath()).isEmpty()) {
            sound = null;
            soundEvent = null;
            return false;
        }
        WeighedSoundEvents adHoc = new WeighedSoundEvents(net.minecraft.network.chat.Component.empty());
        adHoc.addSound(file);
        sound = file;
        soundEvent = adHoc;
        return true;
    }
}
