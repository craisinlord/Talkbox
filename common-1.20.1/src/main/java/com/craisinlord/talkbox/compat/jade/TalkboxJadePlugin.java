package com.craisinlord.talkbox.compat.jade;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class TalkboxJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(NpcJadeProvider.INSTANCE, LivingEntity.class);
        registration.registerBlockDataProvider(NpcJadeBlockProvider.INSTANCE, BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(NpcJadeProvider.INSTANCE, LivingEntity.class);
        registration.registerBlockComponent(NpcJadeBlockProvider.INSTANCE, Block.class);
        NpcJadeOverlay.register(registration);
    }
}
