package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.net.message.QuestRemoved;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.engine.JournalEntry;
import com.craisinlord.talkbox.core.quest.engine.ObjectiveLine;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class QuestMessages {
    private QuestMessages() {}

    static ClientboundMessage forQuest(PlayerQuests quests, TbId quest) {
        Optional<JournalEntry> entry = quests.journalEntry(quest);
        if (entry.isEmpty() || entry.get().state() == QuestState.NOT_STARTED) {
            return new QuestRemoved(quest);
        }
        return delta(quests, entry.get());
    }

    static QuestDelta delta(PlayerQuests quests, JournalEntry entry) {
        QuestDelta base = delta(entry);
        long timer = quests.timeLeftMillis(entry.quest()).orElse(-1);
        long cooldown = quests.cooldownLeftMillis(entry.quest());
        List<QuestDelta.Group> groups = new ArrayList<>();
        for (JournalEntry.GroupLine group : entry.groups()) {
            if (groups.size() >= NetLimits.MAX_OBJECTIVES) {
                break;
            }
            groups.add(new QuestDelta.Group(
                    Texts.clip(group.key(), NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    Texts.clip(Texts.plain(group.label()), NetLimits.MAX_OBJECTIVE_LABEL_CHARS),
                    Math.min(NetLimits.MAX_OBJECTIVES, group.need()),
                    Math.min(NetLimits.MAX_OBJECTIVES, group.done()),
                    Texts.translateKey(group.label())));
        }
        return base.withExtra(new QuestDelta.Extra(timer, entry.failReason(), entry.abandonable(), entry.repeat(),
                clamp(entry.timesCompleted()), clamp(entry.repeatLimit()), cooldown, groups));
    }

    static QuestDelta delta(JournalEntry entry) {
        List<QuestDelta.Objective> objectives = new ArrayList<>();
        for (ObjectiveLine line : entry.objectives()) {
            if (objectives.size() >= NetLimits.MAX_OBJECTIVES) {
                break;
            }
            objectives.add(new QuestDelta.Objective(
                    Texts.clip(line.key(), NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    Texts.clip(line.format(Texts.plain(line.label())), NetLimits.MAX_OBJECTIVE_LABEL_CHARS),
                    clamp(line.progress()),
                    clamp(line.required()),
                    line.done(),
                    line.optional(),
                    line.group() == null ? null : Texts.clip(line.group(), NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    line.bonus(),
                    line.waypoint(),
                    Texts.translateKey(line.label())));
        }
        return new QuestDelta(
                entry.quest(),
                entry.state(),
                Texts.clip(entry.stage() == null ? "" : entry.stage(), NetLimits.MAX_STAGE_KEY_CHARS),
                Texts.clip(Texts.plain(entry.title()), NetLimits.MAX_QUEST_TITLE_CHARS),
                Texts.clip(Texts.plain(entry.stageText()), NetLimits.MAX_JOURNAL_CHARS),
                objectives,
                entry.tracked(),
                entry.category() == null ? null : Texts.clip(entry.category(), NetLimits.MAX_CATEGORY_CHARS),
                entry.icon(),
                Texts.translateKey(entry.title()),
                Texts.translateKey(entry.stageText()),
                false);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(NetLimits.MAX_OBJECTIVE_AMOUNT, value));
    }
}
