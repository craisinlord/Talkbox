package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public final class NpcJadeProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    public static final NpcJadeProvider INSTANCE = new NpcJadeProvider();

    private static final ResourceLocation UID = McIds.talkbox("npc");

    private NpcJadeProvider() {}

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        NpcJadeTooltip.append(tooltip, accessor);
    }

    @Override
    public boolean shouldRequestData(EntityAccessor accessor) {
        return !(accessor.getEntity() instanceof TalkboxNpcEntity npc) || !npc.npcId().isEmpty();
    }

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        Entity entity = accessor.getEntity();
        Player player = accessor.getPlayer();
        if (entity == null || player == null || !Talkbox.isInitialized()) {
            return;
        }
        Optional<NpcHandle> handle = Talkbox.runtime().bindings().handle(entity);
        handle.ifPresent(found -> NpcJadeData.write(data, found, player));
    }
}
