package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.client.sound.TalkboxSoundPlayer;
import com.craisinlord.talkbox.client.world.WorldAnchors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.client.BarkVoiceSink;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.platform.ClientUi;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.world.phys.Vec3;

public final class McClientPlatform implements ClientPlatform {
    private final GlyphMetrics metrics;
    private final McClientUi ui;
    private final TalkboxSoundPlayer sounds;
    private final TbLog log = new McTbLog();
    private Consumer<byte[]> serverSender = frame -> {};

    public McClientPlatform(GlyphMetrics metrics, McClientUi ui, TalkboxSoundPlayer sounds) {
        this.metrics = metrics;
        this.ui = ui;
        this.sounds = sounds;
    }

    public void setServerSender(Consumer<byte[]> sender) {
        this.serverSender = Objects.requireNonNull(sender, "sender");
    }

    @Override
    public void send(byte[] frame) {
        if (Minecraft.getInstance().getConnection() != null) {
            serverSender.accept(frame);
        }
    }

    @Override
    public void playSound(TbId sound, float volume, float pitch) {
        sounds.playSound(sound, volume, pitch);
    }

    @Override
    public void playVoice(TbId clip, float volume) {
        sounds.playVoice(clip, volume);
    }

    @Override
    public void stopVoice() {
        sounds.stopVoice();
    }

    @Override
    public boolean isVoicePlaying() {
        return sounds.isVoicePlaying();
    }

    @Override
    public void playMusic(TbId music, float volume, int fadeInTicks) {
        sounds.playMusic(music, volume, fadeInTicks);
    }

    @Override
    public void stopMusic(int fadeOutTicks) {
        sounds.stopMusic(fadeOutTicks);
    }

    @Override
    public String translate(String key, String fallback) {
        return Language.getInstance().getOrDefault(key, fallback);
    }

    @Override
    public String itemName(TbId item) {
        return BuiltInRegistries.ITEM.getOptional(McIds.toMc(item)).map(found -> new ItemStack(found).getHoverName().getString())
                .orElse(item.toString());
    }

    @Override
    public boolean hasTranslation(String key) {
        return Language.getInstance().has(key);
    }

    @Override
    public GlyphMetrics glyphMetrics() {
        return metrics;
    }

    @Override
    public long nowMillis() {
        return Util.getMillis();
    }

    @Override
    public boolean isSingleplayer() {
        return Minecraft.getInstance().hasSingleplayerServer();
    }

    @Override
    public void setGamePaused(boolean paused) {
        ui.setPauseRequested(paused);
    }

    @Override
    public Path gameDirectory() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? Path.of("").toAbsolutePath() : minecraft.gameDirectory.toPath();
    }

    @Override
    public ClientUi ui() {
        return ui;
    }

    @Override
    public String playerName() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return ClientPlatform.super.playerName();
        }
        return minecraft.player == null ? minecraft.getUser().getName() : minecraft.player.getGameProfile().name();
    }

    @Override
    public BarkVoiceSink barkVoice() {
        return (npc, sound, volume, pitch) -> {
            Minecraft minecraft = Minecraft.getInstance();
            Optional<Vec3> at = WorldAnchors.head(minecraft.level, npc, 1f);
            if (at.isPresent()) {
                sounds.playSoundAt(sound, volume, pitch, at.get().x, at.get().y, at.get().z);
            } else {
                sounds.playSound(sound, volume, pitch);
            }
        };
    }

    @Override
    public TbLog log() {
        return log;
    }
}
