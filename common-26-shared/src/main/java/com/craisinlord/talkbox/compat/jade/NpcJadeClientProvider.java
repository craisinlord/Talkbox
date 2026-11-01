package com.craisinlord.talkbox.compat.jade;

import net.minecraft.resources.Identifier;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public final class NpcJadeClientProvider implements IEntityComponentProvider {
    public static final NpcJadeClientProvider INSTANCE = new NpcJadeClientProvider();

    private NpcJadeClientProvider() {}

    @Override
    public Identifier getUid() {
        return NpcJadeProvider.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        NpcJadeTooltip.append(tooltip, accessor);
    }
}
