package com.craisinlord.talkbox.client.sound;

import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

public final class FadingMusicInstance extends DirectSoundInstance implements TickableSoundInstance {
    private final ResourceLocation track;
    private final float targetVolume;
    private float level;
    private float step;
    private boolean fadingOut;
    private boolean stopped;

    public FadingMusicInstance(ResourceLocation location, float targetVolume, int fadeInTicks) {
        super(location, SoundSource.MUSIC, 0f, 1f, true, true);
        this.track = location;
        this.targetVolume = Math.max(0f, targetVolume);
        this.step = fadeInTicks <= 0 ? 1f : 1f / fadeInTicks;
        this.level = fadeInTicks <= 0 ? 1f : 0f;
        this.volume = this.targetVolume * level;
    }

    public FadingMusicInstance restarted(int fadeInTicks) {
        return new FadingMusicInstance(track, targetVolume, fadeInTicks);
    }

    public void fadeOut(int ticks) {
        fadingOut = true;
        step = ticks <= 0 ? 1f : 1f / ticks;
        if (ticks <= 0) {
            stopped = true;
        }
    }

    @Override
    public void tick() {
        if (stopped) {
            return;
        }
        if (fadingOut) {
            level = Math.max(0f, level - step);
            if (level <= 0f) {
                stopped = true;
            }
        } else {
            level = Math.min(1f, level + step);
        }
        volume = targetVolume * level;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
