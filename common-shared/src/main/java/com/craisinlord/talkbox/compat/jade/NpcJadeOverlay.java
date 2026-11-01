package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.client.TalkboxClient;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IWailaClientRegistration;

final class NpcJadeOverlay {
    static final int HIDE_PRIORITY = 5000;

    private NpcJadeOverlay() {}

    static void register(IWailaClientRegistration registration) {
        registration.addRayTraceCallback(HIDE_PRIORITY, (hit, accessor, original) -> hidden() ? null : accessor);
        registration.addAfterRenderCallback((tooltip, rect, graphics, accessor) -> {
            if (TalkboxClient.ready() && accessor instanceof EntityAccessor target && target.getEntity() != null) {
                TalkboxClient.state().controller().tooltipShown(target.getEntity().getId());
            }
        });
    }

    private static boolean hidden() {
        return TalkboxClient.ready() && TalkboxClient.state().controller().hidesNameplates();
    }
}
