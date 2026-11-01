package com.craisinlord.talkbox.compat.journeymap;

import com.craisinlord.talkbox.core.client.waypoint.WaypointSinks;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;

@JourneyMapPlugin(apiVersion = "2.0.0")
public final class TalkboxJourneyMapPlugin implements IClientPlugin {
    public static final String MOD_ID = "talkbox";

    @Override
    public String getModId() {
        return MOD_ID;
    }

    @Override
    public void initialize(IClientAPI api) {
        WaypointSinks.GLOBAL.register(new JourneyMapWaypoints(api));
    }
}
