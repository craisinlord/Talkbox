package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.api.QuestState;

public enum QuestTransition {
    NONE(null, null),
    STARTED("talkbox.toast.quest_started", "Quest Started"),
    READY_TO_TURN_IN("talkbox.toast.quest_ready", "Quest Ready to Turn In"),
    COMPLETED("talkbox.toast.quest_completed", "Quest Completed"),
    FAILED("talkbox.toast.quest_failed", "Quest Failed");

    private final String translationKey;
    private final String fallbackTitle;

    QuestTransition(String translationKey, String fallbackTitle) {
        this.translationKey = translationKey;
        this.fallbackTitle = fallbackTitle;
    }

    public String translationKey() {
        return translationKey;
    }

    public String fallbackTitle() {
        return fallbackTitle;
    }

    public static QuestTransition between(JournalQuest previous, QuestDelta next) {
        if (previous != null && previous.isOpen() && next.state() == QuestState.TURNED_IN
                && next.extra().timesCompleted() > 0 && next.extra().timesCompleted() <= previous.extra().timesCompleted()) {
            return NONE;
        }
        return between(previous == null ? null : previous.state(), next.state());
    }

    public static QuestTransition between(QuestState before, QuestState after) {
        if (before == after) {
            return NONE;
        }
        switch (after) {
            case ACTIVE:
                return before == null || before == QuestState.NOT_STARTED || before.isFinished() ? STARTED : NONE;
            case COMPLETED:
                return READY_TO_TURN_IN;
            case TURNED_IN:
                return COMPLETED;
            case FAILED:
                return FAILED;
            default:
                return NONE;
        }
    }
}
