package com.craisinlord.talkbox.smoke;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@EventBusSubscriber(modid = "talkbox")
public final class SmokeRegistration {
    private SmokeRegistration() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        event.register(AbilitySmokeTests.class);
        event.register(FightClubSmokeTests.class);
        event.register(ShipSmokeTests.class);
        event.register(BuildSmokeTests.class);
        event.register(TeamSmokeTests.class);
        event.register(CutsceneSmokeTests.class);
        event.register(com.craisinlord.talkbox.compat.sable.VoyageSmokeTests.class);
        event.register(com.craisinlord.talkbox.compat.sable.AssemblySmokeTests.class);
    }
}
