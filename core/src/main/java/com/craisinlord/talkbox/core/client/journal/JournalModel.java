package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JournalModel implements JournalView {
    private static final Comparator<JournalQuest> ORDER = Comparator
            .comparingInt((JournalQuest quest) -> JournalQuest.DEFAULT_CATEGORY.equals(quest.category()) ? 0 : 1)
            .thenComparing(JournalQuest::category, String.CASE_INSENSITIVE_ORDER)
            .thenComparingInt(quest -> rank(quest.state()))
            .thenComparing(JournalQuest::title, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(JournalQuest::id);

    private final Map<TbId, JournalQuest> quests = new HashMap<>();
    private final RelationshipModel relationships = new RelationshipModel();
    private List<JournalQuest> entries = List.of();
    private List<JournalQuest> tracked = List.of();
    private int revision;
    private boolean stale;

    QuestTransition apply(QuestDelta delta) {
        return apply(delta, 0);
    }

    QuestTransition apply(QuestDelta delta, long now) {
        JournalQuest previous = quests.put(delta.questId(), JournalQuest.from(delta, now));
        rebuild();
        return QuestTransition.between(previous, delta);
    }

    boolean remove(TbId questId) {
        if (quests.remove(questId) == null) {
            return false;
        }
        rebuild();
        return true;
    }

    boolean setTracked(TbId questId, boolean value) {
        JournalQuest quest = quests.get(questId);
        if (quest == null || quest.tracked() == value) {
            return false;
        }
        quests.put(questId, quest.withTracked(value));
        rebuild();
        return true;
    }

    void clear() {
        quests.clear();
        relationships.clear();
        rebuild();
    }

    boolean applyRelationships(RelationshipSync sync) {
        boolean changed = relationships.apply(sync);
        if (changed) {
            revision++;
        }
        return changed;
    }

    @Override
    public List<RelationshipEntry> relationships() {
        return relationships.npcs();
    }

    @Override
    public List<RelationshipEntry> factions() {
        return relationships.factions();
    }

    @Override
    public List<JournalQuest> entries() {
        sort();
        return entries;
    }

    @Override
    public List<JournalQuest> tracked() {
        sort();
        return tracked;
    }

    @Override
    public Optional<JournalQuest> find(TbId questId) {
        return Optional.ofNullable(quests.get(questId));
    }

    @Override
    public int size() {
        return quests.size();
    }

    @Override
    public int revision() {
        return revision;
    }

    private void rebuild() {
        stale = true;
        revision++;
    }

    private void sort() {
        if (!stale) {
            return;
        }
        stale = false;
        List<JournalQuest> sorted = new ArrayList<>(quests.values());
        sorted.sort(ORDER);
        List<JournalQuest> trackedOpen = new ArrayList<>();
        for (JournalQuest quest : sorted) {
            if (quest.tracked() && quest.isOpen()) {
                trackedOpen.add(quest);
            }
        }
        entries = List.copyOf(sorted);
        tracked = List.copyOf(trackedOpen);
    }

    private static int rank(QuestState state) {
        switch (state) {
            case COMPLETED:
                return 0;
            case ACTIVE:
                return 1;
            case TURNED_IN:
                return 2;
            case FAILED:
                return 3;
            default:
                return 4;
        }
    }
}
