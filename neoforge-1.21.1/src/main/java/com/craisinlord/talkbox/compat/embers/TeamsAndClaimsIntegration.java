package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.team.Teams;

public final class TeamsAndClaimsIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        Teams.GLOBAL.provider(new TeamsAndClaimsTeams());
        Lands.GLOBAL.provider("embersteamsandclaims", new TeamsAndClaimsLands());
    }
}
