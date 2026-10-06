package com.craisinlord.talkbox.core.content;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public record ResumeSettings(
        From from,
        Mode mode,
        long expiresTicks,
        Set<String> checkpoints,
        Line bridge,
        String bridgeNode,
        TextSource prompt,
        TextSource continueText,
        TextSource restartText) {
    public static final String BRIDGE_NODE = "@resume";
    public static final String BRIDGE_KEY = "bridge";
    public static final TextSource DEFAULT_PROMPT = TextSource.translated("talkbox.resume.prompt", "Pick up where we left off?");
    public static final TextSource DEFAULT_CONTINUE = TextSource.translated("talkbox.resume.continue", "Let's continue.");
    public static final TextSource DEFAULT_RESTART = TextSource.translated("talkbox.resume.restart", "Let's start over.");
    public static final ResumeSettings DEFAULT = new ResumeSettings(From.LINE, Mode.AUTO, 0, Set.of(), null, null, null, null, null);

    public enum From {
        LINE, CHOICE, CHECKPOINT;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<From> byName(String name) {
            return Arrays.stream(values()).filter(value -> value.serializedName().equals(name)).findFirst();
        }

        public static List<String> names() {
            return Arrays.stream(values()).map(From::serializedName).collect(Collectors.toList());
        }
    }

    public enum Mode {
        AUTO, OFFER;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Mode> byName(String name) {
            return Arrays.stream(values()).filter(value -> value.serializedName().equals(name)).findFirst();
        }

        public static List<String> names() {
            return Arrays.stream(values()).map(Mode::serializedName).collect(Collectors.toList());
        }
    }

    public ResumeSettings {
        from = from == null ? From.LINE : from;
        mode = mode == null ? Mode.AUTO : mode;
        expiresTicks = Math.max(0, expiresTicks);
        checkpoints = checkpoints == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(checkpoints));
        prompt = prompt == null ? DEFAULT_PROMPT : prompt;
        continueText = continueText == null ? DEFAULT_CONTINUE : continueText;
        restartText = restartText == null ? DEFAULT_RESTART : restartText;
    }

    public boolean expires() {
        return expiresTicks > 0;
    }

    public boolean expired(long savedAt, long now) {
        return expires() && now - savedAt > expiresTicks;
    }
}
