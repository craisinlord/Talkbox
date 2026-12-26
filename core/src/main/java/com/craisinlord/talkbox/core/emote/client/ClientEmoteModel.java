package com.craisinlord.talkbox.core.emote.client;

import com.craisinlord.talkbox.core.bark.client.BarkVoiceSink;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.net.message.NpcEmoteMessage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class ClientEmoteModel {
    public static final long MILLIS_PER_TICK = 50L;
    public static final long POP_MILLIS = 180L;
    public static final long FADE_MILLIS = 500L;
    public static final float POP_OVERSHOOT = 1.25f;
    public static final float POP_PEAK = 0.6f;
    public static final float RISE_PIXELS = 4f;

    public record EmoteFrame(EmoteCatalog.Style style, int pictureFrame, float alpha, float scale, float rise) {
        public String glyph() {
            return style.glyph();
        }

        public int color() {
            return style.color();
        }

        public float contentHeight() {
            return style.picture() == null ? EmoteCatalog.LINE_HEIGHT * style.glyphScale() : style.picture().height();
        }

        public float height(float padding) {
            return contentHeight() + (style.bubble() ? padding * 2f : 0f);
        }
    }

    private record Active(NpcHandle npc, EmoteCatalog.Style style, long start, long end) {}

    private final Map<String, Active> active = new LinkedHashMap<>();
    private final Function<String, Optional<EmoteCatalog.Style>> lookup;
    private final BarkVoiceSink sounds;

    public ClientEmoteModel() {
        this(EmoteCatalog::style, BarkVoiceSink.SILENT);
    }

    public ClientEmoteModel(Function<String, Optional<EmoteCatalog.Style>> lookup, BarkVoiceSink sounds) {
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.sounds = Objects.requireNonNull(sounds, "sounds");
    }

    public static String key(NpcHandle npc) {
        return npc.kind().name() + "|" + npc.handle();
    }

    public void accept(NpcEmoteMessage message, long nowMillis) {
        String key = key(message.npc());
        Optional<EmoteCatalog.Style> style = lookup.apply(message.emote());
        if (style.isEmpty()) {
            active.remove(key);
            return;
        }
        int ticks = message.durationTicks() == EmoteCatalog.OWN_TICKS ? style.get().ticks() : message.durationTicks();
        long duration = Math.max(1, ticks) * MILLIS_PER_TICK;
        active.remove(key);
        active.put(key, new Active(message.npc(), style.get(), nowMillis, nowMillis + duration));
        EmoteCatalog.Sound sound = style.get().sound();
        if (sound != null) {
            sounds.play(message.npc(), sound.id(), sound.volume(), sound.pitch());
        }
    }

    public void update(long nowMillis) {
        active.values().removeIf(emote -> nowMillis >= emote.end());
    }

    public void clearAll() {
        active.clear();
    }

    public int activeCount() {
        return active.size();
    }

    public List<NpcHandle> activeNpcs() {
        List<NpcHandle> npcs = new ArrayList<>(active.size());
        active.values().forEach(emote -> npcs.add(emote.npc()));
        return npcs;
    }

    public Optional<EmoteFrame> frame(NpcHandle npc, long nowMillis) {
        Active emote = npc == null || active.isEmpty() ? null : active.get(key(npc));
        if (emote == null || nowMillis >= emote.end()) {
            return Optional.empty();
        }
        long elapsed = Math.max(0L, nowMillis - emote.start());
        long remaining = emote.end() - nowMillis;
        float alpha = remaining < FADE_MILLIS ? remaining / (float) FADE_MILLIS : 1f;
        EmoteCatalog.Picture picture = emote.style().picture();
        return Optional.of(new EmoteFrame(emote.style(), picture == null ? 0 : picture.frameAt(elapsed), alpha, popScale(elapsed),
                (1f - alpha) * RISE_PIXELS));
    }

    public static float popScale(long elapsedMillis) {
        if (elapsedMillis >= POP_MILLIS) {
            return 1f;
        }
        float progress = Math.max(0L, elapsedMillis) / (float) POP_MILLIS;
        if (progress < POP_PEAK) {
            return POP_OVERSHOOT * (progress / POP_PEAK);
        }
        float settle = (progress - POP_PEAK) / (1f - POP_PEAK);
        return POP_OVERSHOOT + (1f - POP_OVERSHOOT) * settle;
    }
}
