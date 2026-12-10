package com.craisinlord.talkbox.compat.backpacks;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.server.PlayerItems;

public final class BackpacksIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        PlayerItems.extraSlots(new BackpackSlots());
    }
}
