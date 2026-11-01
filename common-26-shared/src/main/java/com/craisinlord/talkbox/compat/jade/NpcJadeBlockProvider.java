package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

public final class NpcJadeBlockProvider implements IServerDataProvider<BlockAccessor> {
    public static final NpcJadeBlockProvider INSTANCE = new NpcJadeBlockProvider();

    static final Identifier UID = McIds.talkbox("npc_block");

    private NpcJadeBlockProvider() {}

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        Player player = accessor.getPlayer();
        Level level = accessor.getLevel();
        if (player == null || level == null || accessor.getPosition() == null || !Talkbox.isInitialized()) {
            return;
        }
        String handle = BlockHandles.of(level, accessor.getPosition());
        Optional<TbId> npc = Talkbox.runtime().hooks().blockBinding(handle);
        npc.ifPresent(id -> NpcJadeData.write(data, NpcHandle.block(id, handle), player));
    }
}
