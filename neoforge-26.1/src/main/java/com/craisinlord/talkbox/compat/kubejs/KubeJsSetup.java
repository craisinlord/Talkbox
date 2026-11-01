package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.Talkbox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@EventBusSubscriber(modid = Talkbox.MOD_ID)
public final class KubeJsSetup {
    private static final String KUBEJS = "kubejs";

    private KubeJsSetup() {}

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (Talkbox.runtime().loader().isModLoaded(KUBEJS)) {
            event.enqueueWork(() -> TalkboxKubeJS.setup());
        }
    }
}
