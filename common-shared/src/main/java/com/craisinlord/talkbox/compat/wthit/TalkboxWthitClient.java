package com.craisinlord.talkbox.compat.wthit;

import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;

public final class TalkboxWthitClient implements IWailaClientPlugin {
    public static final int HEAD_PRIORITY = 5000;

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.head(NpcWthitTooltip.ENTITY, LivingEntity.class, HEAD_PRIORITY);
        registrar.body(NpcWthitTooltip.ENTITY, LivingEntity.class);
        registrar.body(NpcWthitTooltip.BLOCK, Block.class);
        registrar.eventListener(NpcWthitOverlay.INSTANCE);
    }
}
