package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.client.content.VoiceProfiles;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.config.TextSpeed;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.MarkupResult;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.effect.ColorMath;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.typewriter.BlipSchedule;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.TypewriterSettings;
import com.craisinlord.talkbox.core.typewriter.VoiceProfile;
import com.craisinlord.talkbox.core.typewriter.VoiceSwitchResolver;
import java.util.Optional;
import java.util.function.Supplier;

final class LineBuilder {
    static final String MOOD_TAG = "mood";
    static final String VOICE_TAG = "voice";

    private final ClientPlatform platform;
    private final ClientContentStore content;
    private final Supplier<ClientPreferences> preferences;
    private final Supplier<SyncedServerSettings> settings;
    private final Supplier<String> playerName;

    LineBuilder(ClientPlatform platform, ClientContentStore content, Supplier<ClientPreferences> preferences,
            Supplier<SyncedServerSettings> settings, Supplier<String> playerName) {
        this.platform = platform;
        this.content = content;
        this.preferences = preferences;
        this.settings = settings;
        this.playerName = playerName;
    }

    ActiveLine build(LineRequest request, ThemeDefinition theme) {
        SpeakerDefinition speaker = content.speaker(request.speakerId());
        String name = request.nameOverride() != null
                ? request.nameOverride()
                : displayName(request.speakerId(), speaker);
        StyledText text = parse(request.source(), name, request.lineRef());
        TypewriterSettings typing = typewriterSettings(speaker);
        RevealSchedule schedule = RevealSchedule.compute(text, typing);
        String mood = request.normalizedMood();
        ColorResolver colors = ColorResolver.of(speaker, theme);
        int nameColor = speaker.nameColorOr(colors, theme.nameColor());
        SpeakerPresentation presentation = new SpeakerPresentation(speaker.id(), name,
                preferences.get().highContrast() ? ColorMath.highContrast(nameColor) : nameColor, speaker.portraits().textureFor(mood),
                speaker.portraits().live(), speaker.portraits().face(), mood);
        return new ActiveLine(request, speaker, presentation, colors, schedule,
                planBlips(request, speaker, mood, schedule, typing));
    }

    private String displayName(TbId speakerId, SpeakerDefinition speaker) {
        if (!ClientContentStore.PLAYER_SPEAKER_ID.equals(speakerId)) {
            return ClientText.resolve(platform, speaker.displayName());
        }
        String name = content.findSpeaker(speakerId).map(own -> ClientText.resolve(platform, own.displayName())).orElse("");
        return name == null || name.isEmpty() ? playerName.get() : name;
    }

    StyledText parse(String source, String npcName, String context) {
        MarkupResult result = MarkupParser.lenient().parse(source, new ClientSubstitutions(playerName, npcName));
        if (!result.isClean()) {
            platform.log().debug("Talkbox markup problems in " + context + ": " + result.diagnostics());
        }
        return result.text();
    }

    TypewriterSettings typewriterSettings(SpeakerDefinition speaker) {
        TypewriterSettings base = TypewriterSettings.DEFAULT
                .withCharsPerSecond(speaker.textSpeedOr((float) TypewriterSettings.DEFAULT_CHARS_PER_SECOND));
        TextSpeed speed = settings.get().effectiveTextSpeed(preferences.get().textSpeed());
        if (speed.isInstant()) {
            return base.instant();
        }
        return base.withSpeedMultiplier(speed.charsPerSecond() / (double) TextSpeed.NORMAL.charsPerSecond());
    }

    private BlipSchedule planBlips(LineRequest request, SpeakerDefinition speaker, String mood,
            RevealSchedule schedule, TypewriterSettings typing) {
        if (request.voiceClip() != null || typing.isInstant() || !settings.get().voiceBlips()) {
            return BlipSchedule.EMPTY;
        }
        VoiceProfile voice = VoiceProfiles.toTypewriter(speaker.voiceFor(mood));
        return BlipSchedule.plan(schedule, voice, voiceSwitches(speaker), request.lineRef().hashCode());
    }

    private VoiceSwitchResolver voiceSwitches(SpeakerDefinition speaker) {
        return (current, tag, value, attributes) -> {
            if (MOOD_TAG.equals(tag)) {
                return VoiceProfiles.toTypewriter(speaker.voiceFor(value));
            }
            if (!VOICE_TAG.equals(tag)) {
                return current;
            }
            TbId id = TbId.tryParse(value, speaker.id().namespace());
            if (id == null) {
                return current;
            }
            Optional<SpeakerDefinition> other = content.findSpeaker(id);
            return other.isPresent()
                    ? VoiceProfiles.toTypewriter(other.get().voice())
                    : VoiceProfiles.withSample(current, id);
        };
    }
}
