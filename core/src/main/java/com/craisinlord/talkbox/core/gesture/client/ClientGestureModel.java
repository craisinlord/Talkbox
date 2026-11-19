package com.craisinlord.talkbox.core.gesture.client;

import com.craisinlord.talkbox.core.gesture.Gesture;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.gesture.GestureLayers;
import com.craisinlord.talkbox.core.gesture.GesturePose;
import com.craisinlord.talkbox.core.net.message.NpcGestureMessage;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class ClientGestureModel {
    public static final long MILLIS_PER_TICK = 50L;
    public static final long SWING_MILLIS = 300L;
    public static final float NO_SWING = -1f;

    public static final long UNKNOWN_MILLIS = 2_000L;
    private static final int UNKNOWN_FADE_MILLIS = 250;
    private static final Gesture.Motion STILL = (seconds, out) -> {};

    public record Running(String gesture, long startMillis, long durationMillis) {}

    private record Active(Gesture gesture, long start, long total) {
        boolean over(long now) {
            return now - start >= total;
        }

        Active fadingFrom(long now) {
            long elapsed = Math.max(0L, now - start);
            return total - elapsed <= gesture.fadeOutMillis() ? this : new Active(gesture, start, elapsed + gesture.fadeOutMillis());
        }
    }

    private record Playing(Active current, Active previous) {
        boolean over(long now) {
            return (current == null || current.over(now)) && (previous == null || previous.over(now));
        }
    }

    private final Map<String, Playing> playing = new HashMap<>();
    private final Function<String, Optional<Gesture>> lookup;

    public ClientGestureModel() {
        this(GestureCatalog::find);
    }

    public ClientGestureModel(Function<String, Optional<Gesture>> lookup) {
        this.lookup = Objects.requireNonNull(lookup, "lookup");
    }

    public void accept(NpcGestureMessage message, long nowMillis) {
        String key = message.npc().handle();
        Playing before = playing.get(key);
        Active last = before == null ? null : before.current();
        Active previous = last == null || last.over(nowMillis) ? null : last.fadingFrom(nowMillis);
        if (GestureCatalog.isClear(message.gesture())) {
            if (previous == null) {
                playing.remove(key);
            } else {
                playing.put(key, new Playing(null, previous));
            }
            return;
        }
        Gesture gesture = lookup.apply(message.gesture()).orElseGet(() -> unknown(message.gesture()));
        long shortest = gesture.fadeInMillis() + (long) gesture.fadeOutMillis();
        long total = message.durationTicks() <= 0 ? gesture.durationMillis() : Math.max(shortest, message.durationTicks() * MILLIS_PER_TICK);
        playing.put(key, new Playing(new Active(gesture, nowMillis, total), previous));
    }

    private static Gesture unknown(String name) {
        return new Gesture(GestureCatalog.normalize(name), (int) UNKNOWN_MILLIS, UNKNOWN_FADE_MILLIS, UNKNOWN_FADE_MILLIS, STILL);
    }

    public Optional<Running> running(String npc) {
        Playing entry = playing.isEmpty() ? null : playing.get(npc);
        Active current = entry == null ? null : entry.current();
        return current == null ? Optional.empty() : Optional.of(new Running(current.gesture().name(), current.start(), current.total()));
    }

    public void update(long nowMillis) {
        playing.values().removeIf(entry -> entry.over(nowMillis));
    }

    public void clearAll() {
        playing.clear();
    }

    public int activeCount() {
        return playing.size();
    }

    public boolean sample(String handle, long nowMillis, GesturePose out) {
        out.clear();
        Playing entry = playing.isEmpty() ? null : playing.get(handle);
        if (entry == null || entry.over(nowMillis)) {
            return false;
        }
        GestureLayers layers = new GestureLayers(out);
        add(entry.previous(), nowMillis, layers);
        add(entry.current(), nowMillis, layers);
        return true;
    }

    public float swing(String handle, long nowMillis) {
        Playing entry = playing.isEmpty() ? null : playing.get(handle);
        if (entry == null || entry.current() == null || entry.current().gesture().motion() == STILL) {
            return NO_SWING;
        }
        long elapsed = nowMillis - entry.current().start();
        return elapsed < 0 || elapsed >= SWING_MILLIS ? NO_SWING : elapsed / (float) SWING_MILLIS;
    }

    private static void add(Active active, long now, GestureLayers layers) {
        if (active != null && !active.over(now)) {
            layers.add(active.gesture(), now - active.start(), active.total());
        }
    }
}
