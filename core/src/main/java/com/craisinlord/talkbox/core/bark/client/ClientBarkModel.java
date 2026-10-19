package com.craisinlord.talkbox.core.bark.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkKeys;
import com.craisinlord.talkbox.core.bark.BarkStyle;
import com.craisinlord.talkbox.core.bark.net.BarkClear;
import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.client.content.SpeakerStyle;
import com.craisinlord.talkbox.core.client.content.VoiceProfiles;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.TextSpeed;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.typewriter.Blip;
import com.craisinlord.talkbox.core.typewriter.BlipSchedule;
import com.craisinlord.talkbox.core.typewriter.BlipSounds;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.ScheduleListener;
import com.craisinlord.talkbox.core.typewriter.TypewriterSettings;
import com.craisinlord.talkbox.core.typewriter.VoiceProfile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class ClientBarkModel {
    public static final long MS_PER_TICK = 50L;
    public static final String PLAYER = "player";
    public static final String NPC = "npc";
    public static final String VAR = "var";
    public static final String DEFAULT_ATTRIBUTE = "default";

    private final ClientPlatform platform;
    private final ClientContentStore content;
    private final Supplier<ClientPreferences> preferences;
    private final BarkClientOptions options;
    private final BarkVoiceSink voice;
    private final Map<String, ClientBark> active = new LinkedHashMap<>();
    private final BlipSounds sounds = new BlipSounds();
    private BooleanSupplier blipsAllowed = () -> true;
    private Supplier<TbId> defaultTheme = () -> ThemeDefinition.DEFAULT_ID;
    private boolean showBarks = true;

    public ClientBarkModel(ClientPlatform platform, ClientContentStore content, Supplier<ClientPreferences> preferences,
            BarkClientOptions options, BarkVoiceSink voice) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.content = Objects.requireNonNull(content, "content");
        this.preferences = Objects.requireNonNull(preferences, "preferences");
        this.options = options == null ? BarkClientOptions.DEFAULT : options;
        this.voice = voice == null ? (npc, sound, volume, pitch) -> platform.playSound(sound, volume, pitch) : voice;
    }

    public BarkClientOptions options() {
        return options;
    }

    public boolean showBarks() {
        return showBarks;
    }

    public void blipsAllowed(BooleanSupplier allowed) {
        blipsAllowed = Objects.requireNonNull(allowed, "allowed");
    }

    public void defaultTheme(Supplier<TbId> theme) {
        defaultTheme = Objects.requireNonNull(theme, "theme");
    }

    public void setShowBarks(boolean value) {
        showBarks = value;
        if (!value) {
            active.clear();
        }
    }

    public void accept(BarkPayload payload) {
        accept(payload, platform.nowMillis());
    }

    public void accept(BarkPayload payload, long nowMs) {
        if (payload instanceof BarkShow show) {
            show(show, nowMs);
        } else if (payload instanceof BarkClear clear) {
            clear(clear.npc());
        }
    }

    public boolean show(BarkShow show, long nowMs) {
        Objects.requireNonNull(show, "show");
        if (!showBarks) {
            return false;
        }
        ClientPreferences prefs = preferences.get();
        SpeakerStyle style = new SpeakerStyle();
        style.update(content, show.speakerId(), defaultTheme.get());
        SpeakerDefinition speaker = style.speaker();
        String speakerName = resolve(speaker.displayName());
        StyledText text = parse(show, speakerName);
        TypewriterSettings typing = typewriter(speaker, show, prefs);
        RevealSchedule schedule = RevealSchedule.compute(text, typing);
        BlipSchedule blips = BlipSchedule.EMPTY;
        boolean muted = show.hasStyle(BarkStyle.NO_VOICE);
        if (!muted && blipsAllowed.getAsBoolean() && show.voiceClip() == null && !typing.isInstant()) {
            VoiceProfile profile = VoiceProfiles.toTypewriter(speaker.voiceFor(show.mood().isEmpty() ? null : show.mood()));
            blips = BlipSchedule.plan(schedule, profile, show.barkRef().hashCode());
        }
        float scale = (float) prefs.textScale() * styleScale(show);
        long visibleMs = Math.max(show.displayTicks() * MS_PER_TICK, (long) schedule.totalDurationMs() + options.minHoldMs());
        ClientBark bark = new ClientBark(show, schedule, blips, style, scale, !prefs.cleanFont(), nowMs, nowMs + visibleMs);
        String key = BarkKeys.key(show.npc());
        active.remove(key);
        active.put(key, bark);
        trim(key);
        if (!muted && show.voiceClip() != null) {
            float volume = volume(show, 1f);
            if (volume > 0f) {
                voice.play(show.npc(), show.voiceClip(), volume, 1f);
            }
        }
        return true;
    }

    public void clear(NpcHandle npc) {
        if (npc != null) {
            active.remove(BarkKeys.key(npc));
        }
    }

    public void clearAll() {
        active.clear();
    }

    public void update(long nowMs) {
        Iterator<ClientBark> it = active.values().iterator();
        while (it.hasNext()) {
            ClientBark bark = it.next();
            if (bark.isExpired(nowMs)) {
                it.remove();
                continue;
            }
            int time = bark.elapsedMs(nowMs);
            bark.advance(nowMs, new ScheduleListener() {
                @Override
                public void onBlip(Blip blip) {
                    if (time - blip.timeMs() > options.lateBlipToleranceMs()) {
                        return;
                    }
                    TbId sound = sounds.of(blip);
                    float volume = volume(bark.show(), blip.volume());
                    if (sound != null && volume > 0f) {
                        voice.play(bark.show().npc(), sound, volume, blip.pitch());
                    }
                }
            });
        }
    }

    public Optional<ClientBark> active(NpcHandle npc) {
        return npc == null ? Optional.empty() : Optional.ofNullable(active.get(BarkKeys.key(npc)));
    }

    public Collection<ClientBark> active() {
        return Collections.unmodifiableCollection(active.values());
    }

    public int activeCount() {
        return active.size();
    }

    public List<NpcHandle> activeNpcs() {
        List<NpcHandle> npcs = new ArrayList<>(active.size());
        for (ClientBark bark : active.values()) {
            npcs.add(bark.show().npc());
        }
        return npcs;
    }

    public Optional<BarkFrame> frame(NpcHandle npc, long nowMs, GlyphMetrics metrics) {
        Objects.requireNonNull(metrics, "metrics");
        if (!showBarks || npc == null || active.isEmpty()) {
            return Optional.empty();
        }
        ClientBark bark = active.get(BarkKeys.key(npc));
        if (bark == null || bark.isExpired(nowMs)) {
            return Optional.empty();
        }
        bark.restyle(content, defaultTheme.get());
        boolean reduceMotion = preferences.get().reduceMotion();
        TextLayout layout = bark.layout(options.maxWidth(), metrics);
        float padding = bark.theme().contentPadding(options.padding());
        return Optional.of(new BarkFrame(
                npc,
                layout,
                bark.revealedCount(nowMs),
                bark.elapsedMs(nowMs),
                bark.revealTimes(),
                alpha(bark, nowMs),
                reduceMotion ? 1f : scale(bark, nowMs),
                layout.width() + padding * 2f,
                layout.height() + padding * 2f,
                padding,
                bark.theme(),
                bark.textColor(),
                bark.backgroundOpacity() * alpha(bark, nowMs),
                bark.show().mood(),
                bark.show().styleFlags(),
                bark.isTypingComplete(nowMs),
                reduceMotion,
                bark.seed()));
    }

    float alpha(ClientBark bark, long nowMs) {
        long elapsed = nowMs - bark.startMs();
        long remaining = bark.endMs() - nowMs;
        float in = options.fadeInMs() == 0 ? 1f : clamp01(elapsed / (float) options.fadeInMs());
        float out = options.fadeOutMs() == 0 ? (remaining > 0 ? 1f : 0f) : clamp01(remaining / (float) options.fadeOutMs());
        return Math.min(in, out);
    }

    float scale(ClientBark bark, long nowMs) {
        if (options.scaleInMs() == 0) {
            return 1f;
        }
        float t = clamp01((nowMs - bark.startMs()) / (float) options.scaleInMs());
        float eased = 1f - (1f - t) * (1f - t) * (1f - t);
        return options.startScale() + (1f - options.startScale()) * eased;
    }

    private void trim(String keep) {
        while (active.size() > options.maxActive()) {
            String oldest = null;
            long oldestStart = Long.MAX_VALUE;
            for (Map.Entry<String, ClientBark> entry : active.entrySet()) {
                if (!entry.getKey().equals(keep) && entry.getValue().startMs() < oldestStart) {
                    oldest = entry.getKey();
                    oldestStart = entry.getValue().startMs();
                }
            }
            if (oldest == null) {
                return;
            }
            active.remove(oldest);
        }
    }

    private StyledText parse(BarkShow show, String speakerName) {
        String source = ValueTags.localize(platform::translate, show.translateKey(), show.markup(), show.values());
        return MarkupParser.lenient().parse(source, event -> {
            String tag = event.tag();
            if (PLAYER.equals(tag)) {
                String name = platform.playerName();
                return name == null || name.isEmpty() ? null : name;
            }
            if (NPC.equals(tag)) {
                return speakerName == null || speakerName.isEmpty() ? null : speakerName;
            }
            if (VAR.equals(tag)) {
                return event.attributes().get(DEFAULT_ATTRIBUTE);
            }
            return null;
        }).text();
    }

    private TypewriterSettings typewriter(SpeakerDefinition speaker, BarkShow show, ClientPreferences prefs) {
        double cps = speaker.textSpeedOr((float) TypewriterSettings.DEFAULT_CHARS_PER_SECOND) * options.speedFactor();
        TypewriterSettings base = TypewriterSettings.DEFAULT.withCharsPerSecond(cps);
        TextSpeed speed = prefs.textSpeed();
        if (show.hasStyle(BarkStyle.INSTANT) || speed.isInstant()) {
            return base.instant();
        }
        return base.withSpeedMultiplier(speed.charsPerSecond() / (double) TextSpeed.NORMAL.charsPerSecond());
    }

    private String resolve(TextSource source) {
        return source.localized().resolve(platform::translate);
    }

    private float volume(BarkShow show, float base) {
        float volume = base * (float) preferences.get().voiceVolume() * options.voiceVolume();
        if (show.hasStyle(BarkStyle.WHISPER)) {
            volume *= options.whisperVolume();
        }
        return volume;
    }

    private float styleScale(BarkShow show) {
        if (show.hasStyle(BarkStyle.SHOUT)) {
            return options.shoutScale();
        }
        return show.hasStyle(BarkStyle.WHISPER) ? options.whisperScale() : 1f;
    }

    private static float clamp01(float value) {
        return Float.isNaN(value) ? 0f : Math.max(0f, Math.min(1f, value));
    }
}
