package com.craisinlord.talkbox.core.gesture;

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
import java.util.Optional;
import java.util.Set;

public final class GestureCatalog {
    public static final int MAX_NAME_CHARS = 128;
    public static final int DEFAULT_TICKS = 0;
    public static final int MAX_TICKS = 20 * 60;
    public static final String CLEAR = "none";
    private static final String TALKBOX_PREFIX = "talkbox:";
    private static final List<String> CLEAR_NAMES = List.of("", CLEAR, "stop");

    private static final Map<String, Gesture> GESTURES = new LinkedHashMap<>();
    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        add(2200, 260, 320, GestureMotions::wave, "wave", "hello", "goodbye");
        add(1050, 120, 260, GestureMotions::nod, "nod", "yes", "agree");
        add(1400, 140, 260, GestureMotions::shakeHead, "shake_head", "no", "disagree");
        add(1900, 220, 320, GestureMotions::point, "point");
        add(1500, 220, 340, GestureMotions::shrug, "shrug");
        add(2000, 520, 560, GestureMotions::bow, "bow");
        add(2400, 220, 300, GestureMotions::clap, "clap", "applaud");
        add(2400, 240, 340, GestureMotions::cheer, "cheer", "celebrate");
        add(1900, 220, 320, GestureMotions::salute, "salute");
        add(3000, 360, 400, GestureMotions::think, "think", "ponder");
        add(2200, 220, 400, GestureMotions::facepalm, "facepalm");
        add(2000, 240, 300, GestureMotions::beckon, "beckon");
        add(2200, 240, 340, GestureMotions::laugh, "laugh");
        add(2100, 160, 420, GestureMotions::sigh, "sigh");
        add(1100, 90, 420, GestureMotions::startled, "startled", "flinch");
        add(1900, 260, 340, GestureMotions::offer, "offer", "give");
        add(1900, 220, 320, GestureMotions::shakeFist, "shake_fist", "threaten");
        add(2800, 340, 460, GestureMotions::cry, "cry");
        add(2600, 300, 380, GestureMotions::crossArms, "cross_arms");
    }

    private GestureCatalog() {}

    private static void add(int duration, int fadeIn, int fadeOut, Gesture.Motion motion, String name, String... aliases) {
        GESTURES.put(name, new Gesture(name, duration, fadeIn, fadeOut, motion));
        ALIASES.put(name, name);
        for (String alias : aliases) {
            ALIASES.put(alias, name);
        }
    }

    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        return key.startsWith(TALKBOX_PREFIX) ? key.substring(TALKBOX_PREFIX.length()) : key;
    }

    public static boolean isClear(String name) {
        return CLEAR_NAMES.contains(normalize(name));
    }

    public static Optional<Gesture> builtIn(String name) {
        String target = ALIASES.get(normalize(name));
        return target == null ? Optional.empty() : Optional.of(GESTURES.get(target));
    }

    public static Optional<Gesture> find(String name) {
        Optional<Gesture> builtIn = builtIn(name);
        return builtIn.isPresent() ? builtIn : AddonAnimations.gesture(normalize(name));
    }

    public static boolean isKnown(String name) {
        return isClear(name) || find(name).isPresent();
    }

    public static boolean isWellFormed(String name) {
        return name != null && name.length() <= MAX_NAME_CHARS && (isClear(name) || TbId.tryParse(normalize(name), TbId.DEFAULT_NAMESPACE) != null);
    }

    public static boolean isPackName(String name) {
        return name != null && normalize(name).indexOf(':') > 0 && isWellFormed(name);
    }

    public static Optional<String> problem(String name) {
        if (isKnown(name) || isPackName(name)) {
            return Optional.empty();
        }
        return Optional.of("Unknown gesture '" + name + "'" + Suggestions.didYouMean(normalize(name), accepted()));
    }

    public static List<String> suggestions() {
        List<String> all = new ArrayList<>(names());
        AddonTypes.GESTURES.ids().forEach(id -> all.add(id.toString()));
        all.add(CLEAR);
        return all;
    }

    public static Set<String> names() {
        return Collections.unmodifiableSet(GESTURES.keySet());
    }

    public static Set<String> accepted() {
        return Collections.unmodifiableSet(ALIASES.keySet());
    }

    public static int ticks(double seconds) {
        return seconds <= 0 || !Double.isFinite(seconds) ? DEFAULT_TICKS : (int) Math.max(1, Math.min(MAX_TICKS, Math.round(seconds * 20)));
    }
}
