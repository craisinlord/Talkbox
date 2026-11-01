package com.craisinlord.talkbox.fabric.compat;

import com.craisinlord.talkbox.compat.ftbquests.FtbProgressHook;
import com.craisinlord.talkbox.compat.ftbquests.FtbQuestsIntegration;
import dev.ftb.mods.ftbquests.api.fabric.FTBQuestsEvents;

public final class FabricFtbProgressHook implements FtbProgressHook {
    @Override
    public void install() {
        FTBQuestsEvents.TASK_PROGRESS.register(FtbQuestsIntegration::onTaskProgress);
        FTBQuestsEvents.QUEST_PROGRESS.register(FtbQuestsIntegration::onQuestProgress);
    }
}
