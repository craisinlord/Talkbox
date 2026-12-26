package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class AddonErrors {
    public static final String CONDITION = "condition";
    public static final String ACTION = "action";
    public static final String NODE = "node type";
    public static final String TRIGGER = "trigger event";
    public static final String BARK_TRIGGER = "bark trigger";
    public static final String SEQUENCE_STEP = "sequence step";
    public static final String OBJECTIVE = "quest objective";
    public static final String TEXT_TAG = "text tag";
    public static final String CURRENCY = "currency";
    public static final String TEXT_EFFECT = "text effect";
    public static final String CAMERA = "camera preset";
    public static final String GESTURE = "gesture";
    public static final String WAYPOINT_SINK = "waypoint sink";

    private static final Set<String> CLIENT_KINDS = Set.of(TEXT_EFFECT, CAMERA, GESTURE, WAYPOINT_SINK);
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    private static volatile TbLog log = TbLog.SILENT;

    private AddonErrors() {}

    public static void setLog(TbLog target) {
        log = Objects.requireNonNull(target, "target");
    }

    public static void report(String kind, TbId id, Throwable error) {
        if (REPORTED.add(key(kind, id))) {
            log.error("Talkbox: the " + kind + " " + id + " of the mod '" + id.namespace() + "' failed", error);
        }
    }

    public static void errorOnce(String kind, TbId id, String message, Throwable error) {
        if (REPORTED.add(key(kind, id))) {
            log.error(message, error);
        }
    }

    public static void warnOnce(String kind, TbId id, String message) {
        if (REPORTED.add(key(kind, id))) {
            log.warn(message);
        }
    }

    public static boolean isReported(String kind, TbId id) {
        return !REPORTED.isEmpty() && REPORTED.contains(key(kind, id));
    }

    public static void resetServer() {
        REPORTED.removeIf(key -> CLIENT_KINDS.stream().noneMatch(kind -> key.startsWith(kind + "|")));
    }

    public static void resetClient() {
        REPORTED.removeIf(key -> CLIENT_KINDS.stream().anyMatch(kind -> key.startsWith(kind + "|")));
    }

    private static String key(String kind, TbId id) {
        return kind + "|" + id;
    }
}
