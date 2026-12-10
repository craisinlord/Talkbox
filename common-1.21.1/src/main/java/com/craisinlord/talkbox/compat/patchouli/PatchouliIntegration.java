package com.craisinlord.talkbox.compat.patchouli;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import vazkii.patchouli.api.PatchouliAPI;

public final class PatchouliIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityQueries.GLOBAL.books(PatchouliIntegration::open);
    }

    private static boolean open(UUID player, TbId book, TbId entry, int page) {
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        ServerPlayer online = server == null ? null : server.getPlayerList().getPlayer(player);
        if (online == null) {
            return false;
        }
        ResourceLocation bookId = McIds.toMc(book);
        server.execute(() -> {
            if (entry == null) {
                PatchouliAPI.get().openBookGUI(online, bookId);
            } else {
                PatchouliAPI.get().openBookEntry(online, bookId, McIds.toMc(entry), page);
            }
        });
        return true;
    }
}
