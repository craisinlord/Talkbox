package com.craisinlord.talkbox.compat.ars;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.compat.OnlinePlayers;
import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.api.TbId;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.common.capability.IPlayerCap;
import com.hollingsworth.arsnouveau.api.mana.IManaCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class ArsMagic implements AbilityQueries.Magic {
    @Override
    public boolean knows(UUID player, TbId id) {
        ServerPlayer online = OnlinePlayers.get(player);
        AbstractSpellPart part = GlyphRegistry.getSpellPart(McIds.toMc(id));
        if (online == null || part == null) {
            return false;
        }
        return CapabilityRegistry.getPlayerDataCap(online).map(data -> data.knowsGlyph(part)).orElse(false);
    }

    @Override
    public boolean teach(UUID player, TbId id) {
        ServerPlayer online = OnlinePlayers.get(player);
        AbstractSpellPart part = GlyphRegistry.getSpellPart(McIds.toMc(id));
        if (online == null || part == null) {
            return false;
        }
        IPlayerCap data = CapabilityRegistry.getPlayerDataCap(online).orElse(null);
        if (data == null || data.knowsGlyph(part)) {
            return false;
        }
        boolean unlocked = data.unlockGlyph(part);
        CapabilityRegistry.EventHandler.syncPlayerCap(online);
        return unlocked;
    }

    @Override
    public double maxMana(UUID player) {
        ServerPlayer online = OnlinePlayers.get(player);
        IManaCap mana = online == null ? null : CapabilityRegistry.getMana(online).orElse(null);
        return mana == null ? 0 : mana.getMaxMana();
    }
}
