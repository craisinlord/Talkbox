package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.integration.ExternalQuests;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.platform.TbLog;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.api.event.progress.ProgressType;
import dev.ftb.mods.ftbquests.api.event.progress.QuestProgressEvent;
import dev.ftb.mods.ftbquests.api.event.progress.TaskProgressEvent;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import java.util.List;
import net.minecraft.resources.Identifier;

public final class FtbQuestsIntegration implements Integration {
    private static final List<String> PROGRESS_HOOKS = List.of(
            "com.craisinlord.talkbox.fabric.compat.FabricFtbProgressHook",
            "com.craisinlord.talkbox.neoforge.compat.NeoForgeFtbProgressHook");

    private static TaskType talkToNpcType;
    private static RewardType setFlagType;

    static TaskType talkToNpcType() {
        return talkToNpcType;
    }

    static RewardType setFlagType() {
        return setFlagType;
    }

    public static void onTaskProgress(TaskProgressEvent.Data event) {
        if (event != null && event.type() == ProgressType.COMPLETED) {
            FtbAccess.refreshMarkers(event.progressData().onlineMembers());
        }
    }

    public static void onQuestProgress(QuestProgressEvent.Data event) {
        if (event != null) {
            FtbAccess.refreshMarkers(event.progressData().onlineMembers());
        }
    }

    @Override
    public void register(TbLog log) throws ReflectiveOperationException {
        FtbProgressHook hook = progressHook();
        talkToNpcType = TaskTypes.register(id("talk_to_npc"), TalkToNpcTask::new, () -> Icon.getIcon("minecraft:item/writable_book"));
        setFlagType = RewardTypes.register(id("set_flag"), SetFlagReward::new, () -> Icon.getIcon("minecraft:item/name_tag"));
        if (hook == null) {
            log.warn("FTB Quests integration found no progress event hook for this loader; NPC markers will not refresh when FTB quests complete");
        } else {
            hook.install();
        }
        TalkboxEvents.GLOBAL.register(new TalkTaskListener());
        ExternalQuests.GLOBAL.register(new FtbQuestSystem());
        log.info("FTB Quests integration registered talkbox:talk_to_npc and talkbox:set_flag");
    }

    private static FtbProgressHook progressHook() throws ReflectiveOperationException {
        ClassLoader loader = FtbQuestsIntegration.class.getClassLoader();
        for (String name : PROGRESS_HOOKS) {
            Class<?> type;
            try {
                type = Class.forName(name, false, loader);
            } catch (ClassNotFoundException e) {
                continue;
            }
            return type.asSubclass(FtbProgressHook.class).getDeclaredConstructor().newInstance();
        }
        return null;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("talkbox", path);
    }
}
