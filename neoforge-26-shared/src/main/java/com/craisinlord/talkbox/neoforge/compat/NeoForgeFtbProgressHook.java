package com.craisinlord.talkbox.neoforge.compat;

import com.craisinlord.talkbox.compat.ftbquests.FtbProgressHook;
import com.craisinlord.talkbox.compat.ftbquests.FtbQuestsIntegration;
import dev.ftb.mods.ftbquests.api.neoforge.FTBQuestsEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class NeoForgeFtbProgressHook implements FtbProgressHook {
    @Override
    public void install() {
        NeoForge.EVENT_BUS.addListener((FTBQuestsEvent.TaskProgress event) -> FtbQuestsIntegration.onTaskProgress(event.getEventData()));
        NeoForge.EVENT_BUS.addListener((FTBQuestsEvent.QuestProgress event) -> FtbQuestsIntegration.onQuestProgress(event.getEventData()));
    }
}
