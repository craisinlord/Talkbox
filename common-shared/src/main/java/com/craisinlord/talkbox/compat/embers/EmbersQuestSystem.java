package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.integration.IntegrationLogic;
import dev.tysontheember.embersquesting.quest.Quest;
import dev.tysontheember.embersquesting.quest.Task;
import dev.tysontheember.embersquesting.quest.tasks.CustomTask;
import dev.tysontheember.embersquesting.server.QuestApi;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class EmbersQuestSystem implements ExternalQuestSystem {
    static final String FAIL_TRIGGER = "talkbox";
    private static final String DEFAULT_NAMESPACE = "minecraft:";

    @Override
    public String id() {
        return IntegrationLogic.EMBERS_QUESTING;
    }

    @Override
    public String displayName() {
        return "Ember's Questing";
    }

    @Override
    public ExternalQuestState questState(UUID player, String quest) {
        if (quest == null || quest.isBlank()) {
            return ExternalQuestState.UNKNOWN;
        }
        Optional<ServerPlayer> online = EmbersIntegration.player(player);
        if (online.isEmpty()) {
            return ExternalQuestState.UNKNOWN;
        }
        return map(QuestApi.state(online.get(), quest.trim()));
    }

    @Override
    public ExternalQuestState taskState(UUID player, String quest, String task) {
        ExternalQuestState state = questState(player, quest);
        if (state == ExternalQuestState.UNKNOWN) {
            return state;
        }
        int index = taskIndex(quest, task);
        if (index < 0) {
            return ExternalQuestState.UNKNOWN;
        }
        Optional<ServerPlayer> online = EmbersIntegration.player(player);
        if (online.isEmpty()) {
            return ExternalQuestState.UNKNOWN;
        }
        try {
            QuestApi.TaskProgress progress = QuestApi.taskProgress(online.get(), quest.trim(), index);
            if (progress.target() > 0 && progress.value() >= progress.target()) {
                return ExternalQuestState.COMPLETED;
            }
        } catch (IllegalArgumentException e) {
            return ExternalQuestState.UNKNOWN;
        }
        return state;
    }

    @Override
    public long taskProgress(UUID player, String quest, String task) {
        int index = taskIndex(quest, task);
        if (index < 0 || player == null) {
            return 0L;
        }
        try {
            Optional<ServerPlayer> online = EmbersIntegration.player(player);
            if (online.isPresent()) {
                return QuestApi.taskProgress(online.get(), quest.trim(), index).value();
            }
            Optional<MinecraftServer> server = EmbersIntegration.server();
            return server.map(found -> QuestApi.taskProgress(found, player, quest.trim(), index).value()).orElse(0L);
        } catch (IllegalArgumentException e) {
            return 0L;
        }
    }

    @Override
    public boolean perform(UUID player, ExternalQuestOp op) {
        if (player == null) {
            return false;
        }
        try {
            if (ExternalQuestOp.PROGRESS.equals(op.verb())) {
                return progress(player, op);
            }
            if (!op.hasQuest()) {
                return false;
            }
            Optional<ServerPlayer> online = EmbersIntegration.player(player);
            if (online.isEmpty()) {
                return false;
            }
            ServerPlayer target = online.get();
            String quest = op.quest().trim();
            return switch (op.verb()) {
                case ExternalQuestOp.ACCEPT -> QuestApi.accept(target, quest);
                case ExternalQuestOp.COMPLETE -> QuestApi.complete(target, quest);
                case ExternalQuestOp.FAIL -> QuestApi.fail(target, quest, FAIL_TRIGGER);
                case ExternalQuestOp.RESET -> QuestApi.reset(target, quest);
                default -> false;
            };
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean progress(UUID player, ExternalQuestOp op) {
        if (!op.hasTask() || op.amount() <= 0L) {
            return false;
        }
        String task = op.task().trim();
        Integer index = parseIndex(task);
        if (index == null) {
            Optional<ServerPlayer> online = EmbersIntegration.player(player);
            if (online.isEmpty()) {
                return false;
            }
            QuestApi.progress(online.get(), task, op.amount());
            return true;
        }
        if (!op.hasQuest()) {
            return false;
        }
        String quest = op.quest().trim();
        Optional<ServerPlayer> online = EmbersIntegration.player(player);
        if (online.isPresent()) {
            QuestApi.TaskProgress current = QuestApi.taskProgress(online.get(), quest, index);
            QuestApi.TaskProgress updated = QuestApi.setTaskProgress(online.get(), quest, index, saturatedAdd(current.value(), op.amount()));
            return updated.value() != current.value();
        }
        Optional<MinecraftServer> server = EmbersIntegration.server();
        if (server.isEmpty()) {
            return false;
        }
        QuestApi.TaskProgress current = QuestApi.taskProgress(server.get(), player, quest, index);
        QuestApi.TaskProgress updated = QuestApi.setTaskProgress(server.get(), player, quest, index, saturatedAdd(current.value(), op.amount()));
        return updated.value() != current.value();
    }

    static ExternalQuestState map(String state) {
        if (state == null) {
            return ExternalQuestState.UNKNOWN;
        }
        return switch (state) {
            case "locked" -> ExternalQuestState.LOCKED;
            case "available" -> ExternalQuestState.AVAILABLE;
            case "in_progress" -> ExternalQuestState.ACTIVE;
            case "failed" -> ExternalQuestState.FAILED;
            case "completed", "claimed" -> ExternalQuestState.COMPLETED;
            default -> ExternalQuestState.UNKNOWN;
        };
    }

    static int taskIndex(String quest, String task) {
        if (quest == null || quest.isBlank() || task == null || task.isBlank()) {
            return -1;
        }
        Quest found = QuestApi.book().quest(quest.trim());
        if (found == null) {
            return -1;
        }
        List<Task> tasks = found.tasks();
        String key = task.trim();
        Integer index = parseIndex(key);
        if (index != null) {
            return index < tasks.size() ? index : -1;
        }
        String wanted = withNamespace(key);
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i) instanceof CustomTask custom && withNamespace(custom.id()).equals(wanted)) {
                return i;
            }
        }
        return -1;
    }

    private static Integer parseIndex(String text) {
        if (text.isEmpty()) {
            return null;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return null;
            }
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String withNamespace(String id) {
        return id.indexOf(':') >= 0 ? id : DEFAULT_NAMESPACE + id;
    }

    private static long saturatedAdd(long value, long amount) {
        long sum = value + amount;
        return sum < value ? Long.MAX_VALUE : sum;
    }
}
