package com.craisinlord.talkbox.compat.apotheosis;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class ApotheosisIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityQueries.GLOBAL.worldTiers(ApotheosisIntegration::tier);
    }

    private static int tier(UUID player) {
        ServerPlayer online = player == null ? null : Talkbox.runtime().server().map(server -> server.getPlayerList().getPlayer(player)).orElse(null);
        WorldTier tier = online == null ? null : WorldTier.getTier(online);
        return tier == null ? 0 : tier.ordinal() + 1;
    }
}
