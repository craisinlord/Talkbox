package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.team.Teams;

public final class ClaimsIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        Teams.GLOBAL.provider(new ClaimsTeams());
    }
}
