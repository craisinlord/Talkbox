package com.craisinlord.talkbox.client.sound;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mixin.client.SoundEngineAccessor;
import com.craisinlord.talkbox.mixin.client.SoundManagerAccessor;
import com.mojang.blaze3d.audio.Channel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;

public final class TalkboxSoundPlayer {
    public static final SoundSource VOICE_SOURCE = SoundSource.VOICE;
    public static final int VANILLA_MUSIC_SUPPRESS_INTERVAL = 20;
    public static final int LOST_MUSIC_TICKS = 10;
    public static final int RESTART_FADE_TICKS = 20;

    private final List<FadingMusicInstance> fading = new ArrayList<>();
    private final List<SoundInstance> cutVoices = new ArrayList<>();
    private SoundInstance voice;
    private FadingMusicInstance music;
    private int ticks;
    private int silentTicks;
    private boolean heard;

    public void playSound(TbId sound, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager()
                .play(new DirectSoundInstance(McIds.toMc(sound), VOICE_SOURCE, volume, pitch, false, false));
    }

    public void playSoundAt(TbId sound, float volume, float pitch, double x, double y, double z) {
        Minecraft.getInstance().getSoundManager()
                .play(new PositionalSoundInstance(McIds.toMc(sound), VOICE_SOURCE, volume, pitch, x, y, z));
    }

    public void playVoice(TbId clip, float volume) {
        stopVoice();
        voice = new DirectSoundInstance(McIds.toMc(clip), VOICE_SOURCE, volume, 1f, false, false);
        Minecraft.getInstance().getSoundManager().play(voice);
    }

    public void stopVoice() {
        if (voice == null) {
            return;
        }
        Minecraft.getInstance().getSoundManager().stop(voice);
        cutVoices.add(voice);
        voice = null;
    }

    public boolean isVoicePlaying() {
        return voice != null && isPlaying(voice);
    }

    private static boolean isPlaying(SoundInstance instance) {
        ChannelAccess.ChannelHandle handle = handle(instance);
        return handle != null && !handle.isStopped();
    }

    private static ChannelAccess.ChannelHandle handle(SoundInstance instance) {
        return engine().talkbox$instanceToChannel().get(instance);
    }

    private static SoundEngineAccessor engine() {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        return (SoundEngineAccessor) ((SoundManagerAccessor) sounds).talkbox$soundEngine();
    }

    private void fadeWhilePaused(SoundManager sounds) {
        fading.forEach(instance -> fadeWhilePaused(sounds, instance));
        if (music != null) {
            fadeWhilePaused(sounds, music);
        }
    }

    private static void fadeWhilePaused(SoundManager sounds, FadingMusicInstance instance) {
        ChannelAccess.ChannelHandle handle = handle(instance);
        if (handle == null) {
            return;
        }
        instance.tick();
        if (instance.isStopped()) {
            sounds.stop(instance);
            return;
        }
        float volume = engine().talkbox$calculateVolume(instance);
        handle.execute(channel -> channel.setVolume(volume));
    }

    private void tickVoice(SoundManager sounds, boolean keepVoiceRunning) {
        cutVoices.removeIf(instance -> !isPlaying(instance));
        cutVoices.forEach(sounds::stop);
        ChannelAccess.ChannelHandle handle = voice == null || !keepVoiceRunning ? null : handle(voice);
        if (handle != null) {
            handle.execute(Channel::unpause);
        }
    }

    public void playMusic(TbId track, float volume, int fadeInTicks) {
        stopMusic(fadeInTicks);
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getMusicManager().stopPlaying();
        ticks = 0;
        start(new FadingMusicInstance(McIds.toMc(track), volume, fadeInTicks));
    }

    private void start(FadingMusicInstance instance) {
        music = instance;
        silentTicks = 0;
        heard = false;
        Minecraft.getInstance().getSoundManager().play(instance);
    }

    private void checkMusic(SoundManager sounds) {
        if (music == null) {
            return;
        }
        if (music.isStopped()) {
            music = null;
        } else if (sounds.isActive(music)) {
            heard = true;
            silentTicks = 0;
        } else if (++silentTicks >= LOST_MUSIC_TICKS) {
            if (heard) {
                start(music.restarted(RESTART_FADE_TICKS));
            } else {
                music = null;
            }
        }
    }

    public void stopMusic(int fadeOutTicks) {
        if (music == null) {
            return;
        }
        music.fadeOut(fadeOutTicks);
        if (fadeOutTicks <= 0) {
            Minecraft.getInstance().getSoundManager().stop(music);
        } else {
            fading.add(music);
        }
        music = null;
    }

    public boolean isMusicActive() {
        return music != null || !fading.isEmpty();
    }

    public void tick(boolean keepVoiceRunning) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        tickVoice(sounds, keepVoiceRunning);
        if (keepVoiceRunning && Minecraft.getInstance().isPaused()) {
            fadeWhilePaused(sounds);
        }
        fading.removeIf(instance -> instance.isStopped() || !sounds.isActive(instance));
        checkMusic(sounds);
        if (!isMusicActive()) {
            return;
        }
        if (++ticks % VANILLA_MUSIC_SUPPRESS_INTERVAL == 0) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
        }
    }

    public void stopAll() {
        stopVoice();
        cutVoices.clear();
        stopMusic(0);
        for (FadingMusicInstance instance : fading) {
            instance.fadeOut(0);
            Minecraft.getInstance().getSoundManager().stop(instance);
        }
        fading.clear();
        ticks = 0;
    }
}
