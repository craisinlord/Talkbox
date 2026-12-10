package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.compat.IntegrationSide;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;

public final class AtlasIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        if (IntegrationSide.client()) {
            AtlasWaypoints.register();
        }
    }
}
