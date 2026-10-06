package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.api.QuestState;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record JournalQuest(TbId id, QuestState state, String stageKey, String title, String journal,
        List<QuestDelta.Objective> objectives, boolean tracked, String category, TbId iconItem, QuestDelta.Extra extra, long receivedAt) {
    public static final String DEFAULT_CATEGORY = "main";

    public JournalQuest(TbId id, QuestState state, String stageKey, String title, String journal,
            List<QuestDelta.Objective> objectives, boolean tracked, String category, TbId iconItem) {
        this(id, state, stageKey, title, journal, objectives, tracked, category, iconItem, QuestDelta.Extra.NONE, 0);
    }

    public JournalQuest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(state, "state");
        stageKey = stageKey == null ? "" : stageKey;
        title = title == null ? "" : title;
        journal = journal == null ? "" : journal;
        objectives = objectives == null ? List.of() : List.copyOf(objectives);
        category = category == null || category.isEmpty() ? DEFAULT_CATEGORY : category;
        extra = extra == null ? QuestDelta.Extra.NONE : extra;
    }

    public JournalQuest(TbId id, QuestState state, String stageKey, String title, String journal,
            List<QuestDelta.Objective> objectives, boolean tracked) {
        this(id, state, stageKey, title, journal, objectives, tracked, null, null);
    }

    public static JournalQuest from(QuestDelta delta) {
        return from(delta, 0);
    }

    public static JournalQuest from(QuestDelta delta, long now) {
        return new JournalQuest(delta.questId(), delta.state(), delta.stageKey(), delta.title(), delta.journal(),
                delta.objectives(), delta.tracked(), delta.category(), delta.iconItem(), delta.extra(), now);
    }

    public long timerMillis(long now) {
        if (!extra.hasTimer() || state != QuestState.ACTIVE) {
            return -1;
        }
        return Math.max(0, extra.timerMillis() - Math.max(0, now - receivedAt));
    }

    public long cooldownMillis(long now) {
        if (extra.cooldownMillis() <= 0 || state != QuestState.TURNED_IN) {
            return 0;
        }
        return Math.max(0, extra.cooldownMillis() - Math.max(0, now - receivedAt));
    }

    public boolean canAbandon() {
        return extra.abandonable() && isOpen();
    }

    public Optional<QuestDelta.Group> group(String key) {
        return extra.groups().stream().filter(g -> g.key().equals(key)).findFirst();
    }

    public boolean isOpen() {
        return state == QuestState.ACTIVE || state == QuestState.COMPLETED;
    }

    public boolean readyToTurnIn() {
        return state == QuestState.COMPLETED;
    }

    public JournalQuest withTracked(boolean value) {
        return new JournalQuest(id, state, stageKey, title, journal, objectives, value, category, iconItem, extra, receivedAt);
    }
}
