package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.integration.IntegrationLogic;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestObject;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.util.ProgressChange;
import java.util.UUID;

final class FtbQuestSystem implements ExternalQuestSystem {
    @Override
    public String id() {
        return IntegrationLogic.FTB_QUESTS;
    }

    @Override
    public String displayName() {
        return "FTB Quests";
    }

    @Override
    public ExternalQuestState questState(UUID player, String quest) {
        long id = FtbAccess.parseId(quest);
        if (id == 0L) {
            return ExternalQuestState.UNKNOWN;
        }
        return FtbAccess.withTeam(player, (file, team) -> {
            QuestObjectBase object = file.getBase(id);
            if (object instanceof Task task) {
                return taskState(team, task);
            }
            if (object instanceof Quest found) {
                return questState(team, found);
            }
            if (object instanceof Chapter chapter) {
                return chapterState(team, chapter);
            }
            return ExternalQuestState.UNKNOWN;
        }, ExternalQuestState.UNKNOWN);
    }

    @Override
    public ExternalQuestState taskState(UUID player, String quest, String task) {
        long id = FtbAccess.parseId(task);
        if (id == 0L) {
            return ExternalQuestState.UNKNOWN;
        }
        return FtbAccess.withTeam(player, (file, team) -> {
            Task found = file.getTask(id);
            return found == null ? ExternalQuestState.UNKNOWN : taskState(team, found);
        }, ExternalQuestState.UNKNOWN);
    }

    @Override
    public long taskProgress(UUID player, String quest, String task) {
        long id = FtbAccess.parseId(task);
        if (id == 0L) {
            return 0L;
        }
        return FtbAccess.withTeam(player, (file, team) -> {
            Task found = file.getTask(id);
            return found == null ? 0L : team.getProgress(found);
        }, 0L);
    }

    @Override
    public boolean perform(UUID player, ExternalQuestOp op) {
        long id = FtbAccess.parseId(op.hasTask() ? op.task() : op.quest());
        if (id == 0L) {
            return false;
        }
        boolean done = FtbAccess.withTeam(player, (file, team) -> {
            QuestObjectBase object = file.getBase(id);
            boolean changed;
            if (object instanceof Task task) {
                changed = performTask(team, task, op);
            } else if (!op.hasTask() && object instanceof QuestObject target) {
                changed = performQuest(team, target, player, op);
            } else {
                changed = false;
            }
            if (changed) {
                FtbAccess.refreshMarkers(team.getOnlineMembers());
            }
            return changed;
        }, false);
        return done;
    }

    private static boolean performTask(TeamData team, Task task, ExternalQuestOp op) {
        switch (op.verb()) {
            case ExternalQuestOp.COMPLETE -> team.setProgress(task, task.getMaxProgress());
            case ExternalQuestOp.PROGRESS -> team.addProgress(task, Math.max(1L, op.amount()));
            case ExternalQuestOp.RESET -> team.resetProgress(task);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean performQuest(TeamData team, QuestObject target, UUID player, ExternalQuestOp op) {
        switch (op.verb()) {
            case ExternalQuestOp.COMPLETE -> target.forceProgress(team,
                    new ProgressChange(target.getQuestFile(), target, player).setReset(false).withNotifications());
            case ExternalQuestOp.RESET -> target.forceProgress(team, new ProgressChange(target.getQuestFile(), target, player).setReset(true));
            default -> {
                return false;
            }
        }
        return true;
    }

    private static ExternalQuestState questState(TeamData team, Quest quest) {
        if (team.isCompleted(quest)) {
            return ExternalQuestState.COMPLETED;
        }
        if (team.isStarted(quest)) {
            return ExternalQuestState.ACTIVE;
        }
        return team.canStartTasks(quest) ? ExternalQuestState.AVAILABLE : ExternalQuestState.LOCKED;
    }

    private static ExternalQuestState chapterState(TeamData team, Chapter chapter) {
        if (team.isCompleted(chapter)) {
            return ExternalQuestState.COMPLETED;
        }
        return team.isStarted(chapter) ? ExternalQuestState.ACTIVE : ExternalQuestState.AVAILABLE;
    }

    private static ExternalQuestState taskState(TeamData team, Task task) {
        if (team.isCompleted(task)) {
            return ExternalQuestState.COMPLETED;
        }
        if (team.isStarted(task) || team.getProgress(task) > 0L) {
            return ExternalQuestState.ACTIVE;
        }
        return team.canStartTasks(task.getQuest()) ? ExternalQuestState.AVAILABLE : ExternalQuestState.LOCKED;
    }
}
