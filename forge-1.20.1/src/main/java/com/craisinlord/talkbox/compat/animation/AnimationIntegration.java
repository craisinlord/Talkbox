package com.craisinlord.talkbox.compat.animation;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class AnimationIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        if (FMLEnvironment.dist.isClient()) {
            NpcAnimator.install();
        }
    }
}
