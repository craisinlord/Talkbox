package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class ShipEvents {
    static final TbId SHIP_DEPARTED = TbId.talkbox("ship_departed");
    static final TbId SHIP_ARRIVED = TbId.talkbox("ship_arrived");
    static final TbId VOYAGE_DEPARTED = TbId.talkbox("voyage_departed");
    static final TbId VOYAGE_ARRIVED = TbId.talkbox("voyage_arrived");
    private static final double RANGE = 64;

    private ShipEvents() {}

    static int announce(ServerLevel level, Optional<? extends Entity> npc, Vec3 at, TbId event) {
        return RunningServer.get().map(server -> {
            NpcHandle handle = npc.flatMap(entity -> Talkbox.runtime().bindings().handle(entity)).orElse(null);
            int told = 0;
            for (ServerPlayer player : level.players()) {
                if (player.position().distanceTo(at) <= RANGE && server.postBarkEvent(player.getUUID(), handle, event)) {
                    told++;
                }
            }
            return told;
        }).orElse(0);
    }
}
