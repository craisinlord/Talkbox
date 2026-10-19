package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.SkipRule;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record SequenceDefinition(
        TbId id,
        SkipRule skip,
        boolean lockPlayer,
        boolean hideHud,
        boolean letterbox,
        double letterboxSize,
        Map<String, TbId> participants,
        List<Track> tracks) {

    public static final double DEFAULT_LETTERBOX_SIZE = 0.12;

    public SequenceDefinition {
        Objects.requireNonNull(id, "id");
        skip = skip == null ? SkipRule.ALWAYS : skip;
        participants = Collections.unmodifiableMap(new LinkedHashMap<>(participants));
        tracks = List.copyOf(tracks);
    }

    public record Track(String name, List<Step> steps) {
        public Track {
            Objects.requireNonNull(name, "name");
            steps = List.copyOf(steps);
        }
    }

    public record Step(Double at, boolean async, StepAction action) {
        public Step {
            Objects.requireNonNull(action, "action");
        }

        public Optional<Double> absoluteAt() {
            return Optional.ofNullable(at);
        }
    }

    public Optional<Track> track(String name) {
        return tracks.stream().filter(t -> t.name().equals(name)).findFirst();
    }

    public int trackIndex(String name) {
        for (int i = 0; i < tracks.size(); i++) {
            if (tracks.get(i).name().equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
