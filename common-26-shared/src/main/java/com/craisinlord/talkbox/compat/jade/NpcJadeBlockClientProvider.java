package com.craisinlord.talkbox.compat.jade;

import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public final class NpcJadeBlockClientProvider implements IBlockComponentProvider {
    public static final NpcJadeBlockClientProvider INSTANCE = new NpcJadeBlockClientProvider();

    private NpcJadeBlockClientProvider() {}

    @Override
    public Identifier getUid() {
        return NpcJadeBlockProvider.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        NpcJadeTooltip.appendBlock(tooltip, accessor);
    }
}
