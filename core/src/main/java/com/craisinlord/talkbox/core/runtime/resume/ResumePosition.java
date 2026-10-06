package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;

public record ResumePosition(TbId dialogue, String node, Phase phase, String line, int lineActions, int nodeActions, String choice, int choiceActions,
        int lineCues, List<String> ranCues) {
    public static final int MAX_RAN_CUES = 256;

    public enum Phase { ENTER, EXACT, DONE }

    public ResumePosition {
        Objects.requireNonNull(dialogue, "dialogue");
        Objects.requireNonNull(node, "node");
        phase = phase == null ? Phase.ENTER : phase;
        lineActions = Math.max(0, lineActions);
        nodeActions = Math.max(0, nodeActions);
        choiceActions = Math.max(0, choiceActions);
        ranCues = ranCues.size() <= MAX_RAN_CUES ? List.copyOf(ranCues) : List.copyOf(ranCues.subList(0, MAX_RAN_CUES));
        lineCues = Math.max(lineCues, ranCues.size());
    }

    public ResumePosition(TbId dialogue, String node, Phase phase, String line, int lineActions, int nodeActions, String choice, int choiceActions) {
        this(dialogue, node, phase, line, lineActions, nodeActions, choice, choiceActions, 0, List.of());
    }

    public ResumePosition withRanCues(List<String> cues) {
        return new ResumePosition(dialogue, node, phase, line, lineActions, nodeActions, choice, choiceActions, cues.size(), cues);
    }

    public static ResumePosition enter(TbId dialogue, String node) {
        return new ResumePosition(dialogue, node, Phase.ENTER, null, 0, 0, null, 0);
    }

    public static ResumePosition done(TbId dialogue, String node) {
        return new ResumePosition(dialogue, node, Phase.DONE, null, 0, 0, null, 0);
    }

    public static ResumePosition exact(TbId dialogue, String node, String line, int lineActions, int nodeActions, String choice, int choiceActions) {
        return new ResumePosition(dialogue, node, Phase.EXACT, line, lineActions, nodeActions, choice, choiceActions);
    }

    public static ResumePosition menu(TbId dialogue, String node) {
        return new ResumePosition(dialogue, node, Phase.EXACT, null, 0, Integer.MAX_VALUE, null, 0);
    }

    public String describe() {
        return dialogue + "#" + node + (line == null ? "" : ":" + line) + (phase == Phase.DONE ? " (done)" : "");
    }
}
