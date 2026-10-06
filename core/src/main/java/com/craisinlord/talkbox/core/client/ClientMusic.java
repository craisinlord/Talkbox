package com.craisinlord.talkbox.core.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ClientMusic {
    public enum Channel { DIALOGUE, SEQUENCE }

    private record Track(TbId id, float volume) {
    }

    private final ClientPlatform platform;
    private final Map<Channel, Track> tracks = new EnumMap<>(Channel.class);
    private Channel playing;

    public ClientMusic(ClientPlatform platform) {
        this.platform = Objects.requireNonNull(platform, "platform");
    }

    public void play(Channel channel, TbId track, float volume, int fadeInTicks) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(track, "track");
        float level = Float.isFinite(volume) ? Math.max(0f, volume) : 1f;
        tracks.put(channel, new Track(track, level));
        playing = channel;
        platform.playMusic(track, level, Math.max(0, fadeInTicks));
    }

    public void stop(Channel channel, int fadeOutTicks) {
        Objects.requireNonNull(channel, "channel");
        if (tracks.remove(channel) == null || playing != channel) {
            return;
        }
        int fade = Math.max(0, fadeOutTicks);
        Optional<Channel> next = tracks.keySet().stream().findFirst();
        if (next.isEmpty()) {
            playing = null;
            platform.stopMusic(fade);
            return;
        }
        playing = next.get();
        Track resumed = tracks.get(playing);
        platform.playMusic(resumed.id(), resumed.volume(), fade);
    }

    public boolean isActive(Channel channel) {
        return tracks.containsKey(channel);
    }

    public Optional<TbId> track(Channel channel) {
        return Optional.ofNullable(tracks.get(channel)).map(Track::id);
    }

    public Optional<Channel> playing() {
        return Optional.ofNullable(playing);
    }

    public void reset() {
        if (playing != null) {
            platform.stopMusic(0);
        }
        tracks.clear();
        playing = null;
    }
}
