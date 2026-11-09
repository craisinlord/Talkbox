package com.craisinlord.talkbox.core.api.integration;

import java.util.Objects;

public record ExternalQuestOp(String verb, String quest, String task, long amount) {
    public static final String ACCEPT = "accept";
    public static final String COMPLETE = "complete";
    public static final String FAIL = "fail";
    public static final String RESET = "reset";
    public static final String PROGRESS = "progress";
    public static final String GRANT = "grant";
    public static final String UNLOCK = "unlock";

    public ExternalQuestOp {
        Objects.requireNonNull(verb, "verb");
    }

    public boolean hasQuest() {
        return quest != null && !quest.isEmpty();
    }

    public boolean hasTask() {
        return task != null && !task.isEmpty();
    }

    public String describe() {
        StringBuilder out = new StringBuilder(verb);
        if (hasQuest()) {
            out.append(" quest ").append(quest);
        }
        if (hasTask()) {
            out.append(" task ").append(task);
        }
        if (PROGRESS.equals(verb)) {
            out.append(" by ").append(amount);
        }
        return out.toString();
    }
}
