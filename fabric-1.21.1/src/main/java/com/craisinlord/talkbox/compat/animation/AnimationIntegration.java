package com.craisinlord.talkbox.compat.animation;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.fabric.FabricSide;

public final class AnimationIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        if (FabricSide.client()) {
            NpcAnimator.install();
        }
    }
}
