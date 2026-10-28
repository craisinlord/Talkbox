package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.ObjectiveGroup;
import com.craisinlord.talkbox.core.quest.def.QuestClock;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestLookup;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import com.craisinlord.talkbox.core.quest.def.Repeatability;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class QuestJournal {
    private static final Comparator<JournalEntry> ORDER = Comparator
            .comparingInt((JournalEntry e) -> rank(e.state()))
            .thenComparing(e -> !e.tracked())
            .thenComparing(JournalEntry::quest);

    private QuestJournal() {}

    public static List<JournalEntry> entries(QuestLookup lookup, QuestProgress progress) {
        List<JournalEntry> entries = new ArrayList<>();
        for (Map.Entry<TbId, QuestRecord> entry : progress.records().entrySet()) {
            lookup.quest(entry.getKey())
                    .map(def -> build(def, entry.getValue(), progress.isTracked(entry.getKey())))
                    .ifPresent(entries::add);
        }
        entries.sort(ORDER);
        return entries;
    }

    public static List<JournalEntry> trackedEntries(QuestLookup lookup, QuestProgress progress) {
        List<JournalEntry> entries = new ArrayList<>();
        for (TbId id : progress.tracked()) {
            entry(lookup, progress, id).ifPresent(entries::add);
        }
        return entries;
    }

    public static Optional<JournalEntry> entry(QuestLookup lookup, QuestProgress progress, TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        Optional<QuestRecord> record = progress.get(quest);
        if (def.isEmpty() || record.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(build(def.get(), record.get(), progress.isTracked(quest)));
    }

    public static JournalEntry build(QuestDefinition def, QuestRecord record, boolean tracked) {
        Optional<QuestStage> stage = def.stage(record.stage());
        List<ObjectiveLine> lines = new ArrayList<>();
        List<JournalEntry.GroupLine> groups = new ArrayList<>();
        TextSource stageText = TextSource.EMPTY;
        if (stage.isPresent()) {
            stageText = stage.get().journal();
            List<ObjectiveDefinition> objectives = stage.get().objectives();
            boolean open = record.state() == QuestState.ACTIVE;
            for (int i = 0; i < objectives.size(); i++) {
                ObjectiveDefinition objective = objectives.get(i);
                int value = record.objective(objective.key());
                lines.add(new ObjectiveLine(
                        objective.key(),
                        objective.label(),
                        value,
                        objective.required(),
                        objective.isDone(value),
                        objective.optional(),
                        open && stage.get().accepts(i, record::objective),
                        objective.group(),
                        objective.hasBonus(),
                        objective.waypoint() != null));
            }
            for (ObjectiveGroup group : stage.get().groups()) {
                groups.add(new JournalEntry.GroupLine(group.key(), group.label(), group.need(),
                        stage.get().groupDone(group.key(), record::objective)));
            }
        }
        return new JournalEntry(
                def.id(),
                def.title(),
                def.description(),
                def.category(),
                def.icon(),
                record.state(),
                record.stage(),
                stageText,
                lines,
                tracked,
                def.turnIn(),
                record.timesCompleted(),
                groups,
                record.state() == QuestState.FAILED ? record.failReason() : null,
                def.abandonable() && record.isOpen(),
                repeatKey(def.repeat()),
                def.repeat().limit());
    }

    public static String repeatKey(Repeatability repeat) {
        if (!repeat.repeatable()) {
            return null;
        }
        switch (repeat.cooldown()) {
            case DAILY:
                return repeat.clock() == QuestClock.REAL ? "daily_real" : "daily";
            case WEEKLY:
                return repeat.clock() == QuestClock.REAL ? "weekly_real" : "weekly";
            case TICKS:
                return "cooldown";
            default:
                return "always";
        }
    }

    private static int rank(QuestState state) {
        switch (state) {
            case COMPLETED:
                return 0;
            case ACTIVE:
                return 1;
            case TURNED_IN:
                return 2;
            default:
                return 3;
        }
    }
}
