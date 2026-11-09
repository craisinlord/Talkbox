package com.craisinlord.talkbox.core.api.emote;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;

public final class TalkboxEmote {
    private static final float DEFAULT_SIZE = 9f;
    private static final float MIN_SIZE = 1f;
    private static final float MAX_SIZE = 64f;
    private static final float DEFAULT_SECONDS = 2.5f;
    private static final float MAX_SECONDS = 30f;
    private static final int MAX_FRAMES = 64;
    private static final float DEFAULT_FRAME_SECONDS = 0.1f;

    private String glyph = "";
    private int color = 0xFFFFFFFF;
    private TbId texture;
    private float width = DEFAULT_SIZE;
    private float height = DEFAULT_SIZE;
    private int frames = 1;
    private float frameSeconds = DEFAULT_FRAME_SECONDS;
    private boolean loops = true;
    private float seconds = DEFAULT_SECONDS;
    private boolean bubble = true;
    private TbId sound;
    private float volume = 1f;
    private float pitch = 1f;

    private TalkboxEmote() {}

    public static TalkboxEmote glyph(String glyph, int argb) {
        if (glyph == null || glyph.isBlank()) {
            throw new IllegalArgumentException("An emote needs a glyph");
        }
        TalkboxEmote emote = new TalkboxEmote();
        emote.glyph = glyph.trim();
        emote.color = argb;
        return emote;
    }

    public static TalkboxEmote texture(TbId texture) {
        TalkboxEmote emote = new TalkboxEmote();
        emote.texture = Objects.requireNonNull(texture, "texture");
        return emote;
    }

    public TalkboxEmote size(float newWidth, float newHeight) {
        range("width", newWidth, MIN_SIZE, MAX_SIZE);
        range("height", newHeight, MIN_SIZE, MAX_SIZE);
        TalkboxEmote copy = copy();
        copy.width = newWidth;
        copy.height = newHeight;
        return copy;
    }

    public TalkboxEmote frames(int count, float secondsEach, boolean loop) {
        if (count < 1 || count > MAX_FRAMES) {
            throw new IllegalArgumentException("An emote has 1 to " + MAX_FRAMES + " frames, not " + count);
        }
        range("secondsEach", secondsEach, 0.01f, MAX_SECONDS);
        TalkboxEmote copy = copy();
        copy.frames = count;
        copy.frameSeconds = secondsEach;
        copy.loops = loop;
        return copy;
    }

    public TalkboxEmote seconds(float newSeconds) {
        range("seconds", newSeconds, 0.05f, MAX_SECONDS);
        TalkboxEmote copy = copy();
        copy.seconds = newSeconds;
        return copy;
    }

    public TalkboxEmote bubble(boolean shown) {
        TalkboxEmote copy = copy();
        copy.bubble = shown;
        return copy;
    }

    public TalkboxEmote sound(TbId newSound, float newVolume, float newPitch) {
        range("volume", newVolume, 0f, 4f);
        range("pitch", newPitch, 0.5f, 2f);
        TalkboxEmote copy = copy();
        copy.sound = Objects.requireNonNull(newSound, "newSound");
        copy.volume = newVolume;
        copy.pitch = newPitch;
        return copy;
    }

    private static void range(String name, float value, float min, float max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " " + value + " is not within " + min + ".." + max);
        }
    }

    private TalkboxEmote copy() {
        TalkboxEmote copy = new TalkboxEmote();
        copy.glyph = glyph;
        copy.color = color;
        copy.texture = texture;
        copy.width = width;
        copy.height = height;
        copy.frames = frames;
        copy.frameSeconds = frameSeconds;
        copy.loops = loops;
        copy.seconds = seconds;
        copy.bubble = bubble;
        copy.sound = sound;
        copy.volume = volume;
        copy.pitch = pitch;
        return copy;
    }

    public String glyph() {
        return glyph;
    }

    public int color() {
        return color;
    }

    public Optional<TbId> texture() {
        return Optional.ofNullable(texture);
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public int frames() {
        return frames;
    }

    public float frameSeconds() {
        return frameSeconds;
    }

    public boolean loops() {
        return loops;
    }

    public float seconds() {
        return seconds;
    }

    public boolean bubble() {
        return bubble;
    }

    public Optional<TbId> sound() {
        return Optional.ofNullable(sound);
    }

    public float volume() {
        return volume;
    }

    public float pitch() {
        return pitch;
    }
}
