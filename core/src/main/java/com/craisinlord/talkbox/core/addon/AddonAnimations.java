package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.emote.TalkboxEmote;
import com.craisinlord.talkbox.core.api.gesture.TalkboxGesture;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.Gesture;
import com.craisinlord.talkbox.core.gesture.GestureDegrees;
import java.util.Optional;

public final class AddonAnimations {
    private AddonAnimations() {}

    public static Optional<Gesture> gesture(String name) {
        return id(name).flatMap(id -> AddonTypes.GESTURES.get(id).map(gesture -> gesture(id, gesture)));
    }

    public static Optional<EmoteCatalog.Style> emote(String name) {
        return id(name).flatMap(AddonTypes.EMOTES::get).map(AddonAnimations::style);
    }

    private static Optional<TbId> id(String name) {
        return name.indexOf(':') <= 0 ? Optional.empty() : Optional.ofNullable(TbId.tryParse(name, TbId.DEFAULT_NAMESPACE));
    }

    private static Gesture gesture(TbId id, TalkboxGesture gesture) {
        int fadeIn = Math.max(1, Math.round(gesture.fadeInSeconds() * 1000f));
        int fadeOut = Math.max(1, Math.round(gesture.fadeOutSeconds() * 1000f));
        int duration = Math.max(fadeIn + fadeOut, Math.round(gesture.seconds() * 1000f));
        return new Gesture(id.toString(), duration, fadeIn, fadeOut, (seconds, out) -> {
            if (AddonErrors.isReported(AddonErrors.GESTURE, id)) {
                return;
            }
            try {
                gesture.motion().pose(seconds, new GestureDegrees(out));
                if (!out.isFinite()) {
                    throw new IllegalStateException("The pose has values that are not numbers");
                }
            } catch (RuntimeException | LinkageError e) {
                out.clear();
                AddonErrors.report(AddonErrors.GESTURE, id, e);
            }
        });
    }

    private static EmoteCatalog.Style style(TalkboxEmote emote) {
        EmoteCatalog.Picture picture = emote.texture().map(texture -> new EmoteCatalog.Picture(texture, emote.width(), emote.height(), emote.frames(),
                Math.round(emote.frameSeconds() * 1000f), emote.loops())).orElse(null);
        EmoteCatalog.Sound sound = emote.sound().map(id -> new EmoteCatalog.Sound(id, emote.volume(), emote.pitch())).orElse(null);
        return new EmoteCatalog.Style(emote.glyph(), emote.color(), emote.height() / EmoteCatalog.LINE_HEIGHT, picture,
                Math.max(1, Math.round(emote.seconds() * 20f)), emote.bubble(), sound);
    }
}
