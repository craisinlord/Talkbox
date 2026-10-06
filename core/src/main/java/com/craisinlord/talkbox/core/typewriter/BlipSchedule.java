package com.craisinlord.talkbox.core.typewriter;

import java.util.List;
import java.util.Objects;

public final class BlipSchedule {
    public static final BlipSchedule EMPTY = new BlipSchedule(List.of());

    private final List<Blip> blips;

    private BlipSchedule(List<Blip> blips) {
        this.blips = List.copyOf(blips);
    }

    public static BlipSchedule plan(RevealSchedule schedule, VoiceProfile voice, long seed) {
        return plan(schedule, voice, VoiceSwitchResolver.NONE, seed);
    }

    public static BlipSchedule plan(RevealSchedule schedule, VoiceProfile voice, VoiceSwitchResolver resolver, long seed) {
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(voice, "voice");
        Objects.requireNonNull(resolver, "resolver");
        return new BlipSchedule(new BlipPlanner(schedule, voice, resolver, seed).plan());
    }

    public List<Blip> blips() {
        return blips;
    }

    public int size() {
        return blips.size();
    }

    public Blip get(int index) {
        return blips.get(index);
    }

    public boolean isEmpty() {
        return blips.isEmpty();
    }
}
