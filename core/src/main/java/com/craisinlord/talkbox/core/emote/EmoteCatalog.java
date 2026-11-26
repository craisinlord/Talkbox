package com.craisinlord.talkbox.core.emote;

import com.craisinlord.talkbox.core.addon.AddonAnimations;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class EmoteCatalog {
    public static final int OWN_TICKS = 0;
    public static final int DEFAULT_TICKS = 50;
    public static final int MAX_TICKS = 20 * 30;
    public static final int MAX_NAME_CHARS = 128;
    public static final int MAX_LITERAL_CODE_POINTS = 3;
    public static final int LITERAL_COLOR = 0xFFFFFFFF;
    public static final float LINE_HEIGHT = 9f;
    public static final float PICTURE_SIZE = 13f;
    private static final int MILLIS_PER_TICK = 50;
    public static final String CLEAR = "none";
    private static final String TALKBOX_PREFIX = "talkbox:";

    public record Picture(TbId texture, float width, float height, int frames, int frameMillis, boolean loops) {
        public Picture {
            Objects.requireNonNull(texture, "texture");
            if (frames < 1 || frameMillis < 1) {
                throw new IllegalArgumentException("A picture needs a frame and a frame time");
            }
        }

        public int frameAt(long elapsedMillis) {
            long frame = Math.max(0L, elapsedMillis) / frameMillis;
            return (int) (loops ? frame % frames : Math.min(frames - 1L, frame));
        }
    }

    public record Sound(TbId id, float volume, float pitch) {
        public Sound {
            Objects.requireNonNull(id, "id");
        }
    }

    public record Style(String glyph, int color, float glyphScale, Picture picture, int ticks, boolean bubble, Sound sound) {
        public Style {
            Objects.requireNonNull(glyph, "glyph");
        }

        public Style(String glyph, int color) {
            this(glyph, color, 1f, null, DEFAULT_TICKS, true, null);
        }
    }

    private static final Map<String, String> MAIN_NAMES = new LinkedHashMap<>();
    private static final Map<String, Style> STYLES = build();

    private EmoteCatalog() {}

    private static Map<String, Style> build() {
        Map<String, Style> map = new LinkedHashMap<>();
        put(map, "exclaim", "!", "exclaim", "exclamation", "alert", "surprised");
        put(map, "question", "?", "question", "confused");
        put(map, "shock", "!!", "shock", "shocked");
        put(map, "interrobang", "!?", "?!", "interrobang");
        put(map, "thinking", "...", "…", "ellipsis", "thinking", "silence");
        put(map, "heart", "heart", "love");
        put(map, "angry", "angry", "anger", "mad");
        put(map, "music", "music", "note", "sing");
        put(map, "sweat", "sweat", "nervous");
        put(map, "sleep", "sleep", "sleepy", "zzz");
        put(map, "idea", "idea", "lightbulb");
        put(map, "happy", "happy", "smile", "joy");
        put(map, "sad", "sad");
        put(map, "star", "star", "sparkle");
        return Collections.unmodifiableMap(map);
    }

    private static void put(Map<String, Style> map, String picture, String... names) {
        TbId texture = TbId.talkbox("textures/emote/" + picture + ".png");
        Style style = new Style("", LITERAL_COLOR, 1f, new Picture(texture, PICTURE_SIZE, PICTURE_SIZE, 1, DEFAULT_TICKS * MILLIS_PER_TICK, false),
                DEFAULT_TICKS, true, null);
        for (String name : names) {
            map.put(name, style);
            MAIN_NAMES.put(name, names[0]);
        }
    }

    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String trimmed = name.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith(TALKBOX_PREFIX)) {
            trimmed = trimmed.substring(TALKBOX_PREFIX.length());
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    public static boolean isClear(String name) {
        String key = normalize(name);
        return key.isEmpty() || key.equals(CLEAR);
    }

    public static Optional<Style> style(String name) {
        if (isClear(name)) {
            return Optional.empty();
        }
        Style known = STYLES.get(normalize(name));
        if (known != null) {
            return Optional.of(known);
        }
        Optional<Style> addon = AddonAnimations.emote(normalize(name));
        if (addon.isPresent()) {
            return addon;
        }
        String literal = name.trim();
        if (literal.codePointCount(0, literal.length()) <= MAX_LITERAL_CODE_POINTS) {
            return Optional.of(new Style(literal, LITERAL_COLOR));
        }
        return Optional.empty();
    }

    public static int ticks(double seconds) {
        return seconds <= 0 || !Double.isFinite(seconds) ? OWN_TICKS : (int) Math.max(1, Math.min(MAX_TICKS, Math.round(seconds * 20)));
    }

    public static Optional<String> mainName(String name) {
        return Optional.ofNullable(MAIN_NAMES.get(normalize(name)));
    }

    public static boolean isPackName(String name) {
        String key = normalize(name);
        return key.indexOf(':') > 0 && key.length() <= MAX_NAME_CHARS && TbId.tryParse(key, TbId.DEFAULT_NAMESPACE) != null;
    }

    public static Optional<String> problem(String name) {
        if (isClear(name) || style(name).isPresent() || isPackName(name)) {
            return Optional.empty();
        }
        return Optional.of("Unknown emote '" + name + "'" + Suggestions.didYouMean(normalize(name), names()));
    }

    public static List<String> suggestions() {
        List<String> all = new ArrayList<>(names());
        AddonTypes.EMOTES.ids().forEach(id -> all.add(id.toString()));
        all.add(CLEAR);
        return all;
    }

    public static Set<String> names() {
        return STYLES.keySet();
    }
}
