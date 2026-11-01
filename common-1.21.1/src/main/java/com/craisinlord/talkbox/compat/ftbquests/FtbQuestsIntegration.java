package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.integration.ExternalQuests;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.platform.TbLog;
import dev.architectury.event.EventResult;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.events.ObjectCompletedEvent;
import dev.ftb.mods.ftbquests.events.ObjectStartedEvent;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.resources.ResourceLocation;

public final class FtbQuestsIntegration implements Integration {
    private static TaskType talkToNpcType;
    private static RewardType setFlagType;

    static TaskType talkToNpcType() {
        return talkToNpcType;
    }

    static RewardType setFlagType() {
        return setFlagType;
    }

    @Override
    public void register(TbLog log) {
        talkToNpcType = TaskTypes.register(id("talk_to_npc"), TalkToNpcTask::new, () -> Icon.getIcon("minecraft:item/writable_book"));
        setFlagType = RewardTypes.register(id("set_flag"), SetFlagReward::new, () -> Icon.getIcon("minecraft:item/name_tag"));
        ObjectCompletedEvent.QUEST.register(event -> {
            FtbAccess.refreshMarkers(event.getOnlineMembers());
            return EventResult.pass();
        });
        ObjectCompletedEvent.TASK.register(event -> {
            FtbAccess.refreshMarkers(event.getOnlineMembers());
            return EventResult.pass();
        });
        ObjectStartedEvent.QUEST.register(event -> {
            FtbAccess.refreshMarkers(event.getOnlineMembers());
            return EventResult.pass();
        });
        TalkboxEvents.GLOBAL.register(new TalkTaskListener());
        ExternalQuests.GLOBAL.register(new FtbQuestSystem());
        log.info("FTB Quests integration registered talkbox:talk_to_npc and talkbox:set_flag");
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("talkbox", path);
    }
}
