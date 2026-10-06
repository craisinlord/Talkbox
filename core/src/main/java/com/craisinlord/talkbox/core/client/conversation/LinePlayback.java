package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraMove;
import com.craisinlord.talkbox.core.client.camera.CameraSide;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.content.TextCue;
import com.craisinlord.talkbox.core.markup.MarkupValues;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.sequence.Easing;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.typewriter.Blip;
import com.craisinlord.talkbox.core.typewriter.BlipSounds;
import com.craisinlord.talkbox.core.typewriter.ScheduleListener;
import com.craisinlord.talkbox.core.typewriter.TimedEvent;
import java.util.Map;
import java.util.function.Supplier;

final class LinePlayback implements ScheduleListener {
    static final int LATE_BLIP_TOLERANCE_MS = 120;
    static final String SOUND = "sound";
    static final String MUSIC = "music";
    static final String MOOD = "mood";
    static final String CAMERA = "camera";
    static final String VOLUME = "volume";
    static final String PITCH = "pitch";
    static final String FADE = "fade";
    static final String DURATION = "duration";
    static final String EASE = "ease";
    static final String SIDE = "side";
    static final String ZOOM = "zoom";
    static final String DISTANCE = "distance";
    static final String HEIGHT = "height";
    static final String ROLL = "roll";

    private final ClientPlatform platform;
    private final Supplier<ClientPreferences> preferences;
    private final PlaybackSink sink;
    private final BlipSounds sounds = new BlipSounds();
    private int timeMs;
    private boolean skipping;

    LinePlayback(ClientPlatform platform, Supplier<ClientPreferences> preferences, PlaybackSink sink) {
        this.platform = platform;
        this.preferences = preferences;
        this.sink = sink;
    }

    void begin(int timeMs, boolean skipping) {
        this.timeMs = timeMs;
        this.skipping = skipping;
    }

    @Override
    public void onBlip(Blip blip) {
        if (skipping || timeMs - blip.timeMs() > LATE_BLIP_TOLERANCE_MS) {
            return;
        }
        float volume = blip.volume() * (float) preferences.get().voiceVolume();
        TbId sound = sounds.of(blip);
        if (volume > 0f && sound != null) {
            platform.playSound(sound, volume, blip.pitch());
        }
    }

    @Override
    public void onEvent(TimedEvent timed) {
        StyledText.Event event = timed.event();
        String tag = event.tag();
        if (SOUND.equals(tag)) {
            if (!skipping) {
                playSound(event);
            }
        } else if (MUSIC.equals(tag)) {
            sink.music(event.value(), MarkupValues.numberOr(event.attributes().get(FADE), 0));
        } else if (MOOD.equals(tag)) {
            sink.mood(event.value());
        } else if (CAMERA.equals(tag)) {
            sink.camera(event.value(), cameraTune(event), cameraMove(event));
        } else if (TextCue.isCue(tag)) {
            sink.cue();
        }
    }

    private static CameraTune cameraTune(StyledText.Event event) {
        Map<String, String> attributes = event.attributes();
        return new CameraTune(CameraSide.byKey(attributes.get(SIDE)).orElse(null), MarkupValues.numberOr(attributes.get(ZOOM), 1),
                MarkupValues.numberOr(attributes.get(DISTANCE), 1), MarkupValues.numberOr(attributes.get(HEIGHT), 0),
                (float) MarkupValues.numberOr(attributes.get(ROLL), 0));
    }

    private static CameraMove cameraMove(StyledText.Event event) {
        double seconds = MarkupValues.numberOr(event.attributes().get(DURATION), -1);
        return new CameraMove(seconds < 0 ? null : (int) Math.round(seconds * 1000.0),
                Easing.byKey(event.attributes().get(EASE)).orElse(null));
    }

    private void playSound(StyledText.Event event) {
        TbId sound = TbId.tryParse(event.value(), TbId.DEFAULT_NAMESPACE);
        if (sound == null) {
            return;
        }
        float volume = (float) MarkupValues.numberOr(event.attributes().get(VOLUME), 1.0);
        float pitch = (float) MarkupValues.numberOr(event.attributes().get(PITCH), 1.0);
        platform.playSound(sound, volume, pitch);
    }
}
