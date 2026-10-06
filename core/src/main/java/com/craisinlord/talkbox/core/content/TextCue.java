package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.logic.Action;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public sealed interface TextCue {
    String ACTION_TAG = "action";
    String GESTURE_TAG = "gesture";
    String EMOTE_TAG = "emote";
    Set<String> TAGS = Set.of(ACTION_TAG, GESTURE_TAG, EMOTE_TAG);

    static String action(String identity) {
        if (!identity.startsWith(ACTION_TAG + " ")) {
            return null;
        }
        int end = identity.indexOf(' ', ACTION_TAG.length() + 1);
        return end < 0 ? identity : identity.substring(0, end);
    }

    static boolean isCue(String tag) {
        return TAGS.contains(tag);
    }

    String identity();

    record Run(String name, List<Action> actions, String identity) implements TextCue {
        public Run {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(identity, "identity");
            actions = List.copyOf(actions);
        }

        public Run(String name, List<Action> actions) {
            this(name, actions, "action " + name);
        }
    }

    record Gesture(String name, int ticks) implements TextCue {
        public Gesture {
            Objects.requireNonNull(name, "name");
        }

        @Override
        public String identity() {
            return "gesture " + name + " " + ticks;
        }
    }

    record Emote(String name, int ticks) implements TextCue {
        public Emote {
            Objects.requireNonNull(name, "name");
        }

        @Override
        public String identity() {
            return "emote " + name + " " + ticks;
        }
    }
}
