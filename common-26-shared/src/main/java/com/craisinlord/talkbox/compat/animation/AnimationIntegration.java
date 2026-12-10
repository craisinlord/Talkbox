package com.craisinlord.talkbox.compat.animation;

import com.craisinlord.talkbox.client.entity.NpcModelAnimations;
import com.craisinlord.talkbox.compat.IntegrationSide;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;

public final class AnimationIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        if (IntegrationSide.client()) {
            NpcModelAnimations.use(new NpcAnimator());
        }
    }
}
