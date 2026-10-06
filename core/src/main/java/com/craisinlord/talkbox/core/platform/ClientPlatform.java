package com.craisinlord.talkbox.core.platform;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.client.BarkVoiceSink;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import java.nio.file.Path;

public interface ClientPlatform {
    void send(byte[] frame);

    void playSound(TbId sound, float volume, float pitch);

    void playVoice(TbId clip, float volume);

    void stopVoice();

    boolean isVoicePlaying();

    void playMusic(TbId music, float volume, int fadeInTicks);

    void stopMusic(int fadeOutTicks);

    String translate(String key, String fallback);

    boolean hasTranslation(String key);

    GlyphMetrics glyphMetrics();

    long nowMillis();

    boolean isSingleplayer();

    void setGamePaused(boolean paused);

    Path gameDirectory();

    ClientUi ui();

    default String itemName(TbId item) {
        return item.toString();
    }

    default String playerName() {
        return "Player";
    }

    default BarkVoiceSink barkVoice() {
        return (npc, sound, volume, pitch) -> playSound(sound, volume, pitch);
    }

    TbLog log();
}
