package com.craisinlord.talkbox.compat.irons;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.compat.OnlinePlayers;
import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.api.TbId;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class IronsMagic implements AbilityQueries.Magic {
    @Override
    public boolean knows(UUID player, TbId id) {
        ServerPlayer online = OnlinePlayers.get(player);
        AbstractSpell spell = spell(id);
        return online != null && spell != null && spell.isLearned(online);
    }

    @Override
    public boolean teach(UUID player, TbId id) {
        ServerPlayer online = OnlinePlayers.get(player);
        AbstractSpell spell = spell(id);
        if (online == null || spell == null || spell.isLearned(online)) {
            return false;
        }
        MagicData.getPlayerMagicData(online).getSyncedData().learnSpell(spell);
        return true;
    }

    @Override
    public double maxMana(UUID player) {
        ServerPlayer online = OnlinePlayers.get(player);
        return online == null ? 0 : online.getAttributeValue(AttributeRegistry.MAX_MANA.get());
    }

    private static AbstractSpell spell(TbId id) {
        AbstractSpell spell = SpellRegistry.getSpell(McIds.toMc(id));
        return spell == null || spell == SpellRegistry.none() ? null : spell;
    }
}
