package com.craisinlord.talkbox.core.behavior;

import java.util.List;
import java.util.Objects;

public sealed interface Activity {
    String STAND = "stand";
    String WANDER = "wander";
    String PATROL = "patrol";
    String SIT = "sit";
    String SLEEP = "sleep";
    String VANILLA = "vanilla";
    List<String> NAMES = List.of(STAND, WANDER, PATROL, SIT, SLEEP, VANILLA);

    Activity STANDING = new Stand(null);

    String name();

    default boolean usesPose() {
        return false;
    }

    record Stand(String pose) implements Activity {
        public Stand {
            pose = pose == null || pose.isBlank() ? null : pose;
        }

        @Override
        public String name() {
            return STAND;
        }

        @Override
        public boolean usesPose() {
            return pose != null;
        }
    }

    record Wander(double radius, double speed) implements Activity {
        @Override
        public String name() {
            return WANDER;
        }
    }

    record Patrol(PatrolSpec spec) implements Activity {
        public Patrol {
            Objects.requireNonNull(spec, "spec");
        }

        @Override
        public String name() {
            return PATROL;
        }
    }

    record Sit() implements Activity {
        @Override
        public String name() {
            return SIT;
        }

        @Override
        public boolean usesPose() {
            return true;
        }
    }

    record Sleep() implements Activity {
        @Override
        public String name() {
            return SLEEP;
        }

        @Override
        public boolean usesPose() {
            return true;
        }
    }

    record Vanilla() implements Activity {
        @Override
        public String name() {
            return VANILLA;
        }
    }

    static boolean isKnown(String name) {
        return name != null && NAMES.contains(name);
    }
}
