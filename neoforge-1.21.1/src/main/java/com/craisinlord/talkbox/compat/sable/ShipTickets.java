package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelTicketInfo;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;

final class ShipTickets {
    private ShipTickets() {}

    static void keepOnly(MinecraftServer server, SubLevelLoadingTicketType<Unit> type, Set<UUID> kept) {
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null || container.getAllTickets().isEmpty()) {
                continue;
            }
            for (UUID id : List.copyOf(container.getAllTickets().keySet())) {
                SubLevelTicketInfo info = container.getAllTickets().get(id);
                if (!kept.contains(id) && info != null && info.tickets().stream().anyMatch(ticket -> ticket.type().equals(type))) {
                    ShipIndex.byId(level, id).ifPresent(ship -> container.removeForceLoadTicket(ship, type, Unit.INSTANCE));
                }
            }
        }
    }
}
