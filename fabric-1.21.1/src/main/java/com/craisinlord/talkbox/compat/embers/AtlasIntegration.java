package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.fabric.FabricSide;

public final class AtlasIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        if (FabricSide.client()) {
            AtlasWaypoints.register();
        }
    }
}
