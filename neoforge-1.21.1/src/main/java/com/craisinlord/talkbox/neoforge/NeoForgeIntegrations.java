package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

final class NeoForgeIntegrations {
    static final List<Descriptor> ABILITIES = List.of(
            Descriptor.of(AbilityIntegrations.ICE_AND_FIRE, "Ice and Fire", "iceandfire", "com.craisinlord.talkbox.compat.iceandfire.IceAndFireIntegration"),
            Descriptor.of(AbilityIntegrations.IRONS_SPELLBOOKS, "Iron's Spells 'n Spellbooks", "irons_spellbooks", "com.craisinlord.talkbox.compat.irons.IronsIntegration"),
            Descriptor.of(AbilityIntegrations.ARS_NOUVEAU, "Ars Nouveau", "ars_nouveau", "com.craisinlord.talkbox.compat.ars.ArsIntegration"),
            Descriptor.of(AbilityIntegrations.BETTER_COMBAT, "Better Combat", "bettercombat", "com.craisinlord.talkbox.compat.bettercombat.BetterCombatIntegration"),
            Descriptor.of(AbilityIntegrations.CREATE, "Create", "create", "com.craisinlord.talkbox.compat.create.CreateIntegration"),
            new Descriptor(AbilityIntegrations.AERONAUTICS, "Create Aeronautics", List.of("create", "sable"), "com.craisinlord.talkbox.compat.sable.SableIntegration"),
            Descriptor.of(AbilityIntegrations.FAMILIARS, "Familiars", "familiarslib", "com.craisinlord.talkbox.compat.familiars.FamiliarsIntegration"),
            Descriptor.of(AbilityIntegrations.WAYSTONES, "Waystones", "waystones", "com.craisinlord.talkbox.compat.waystones.WaystonesIntegration"),
            Descriptor.of(AbilityIntegrations.CURIOS, "Curios", "curios", "com.craisinlord.talkbox.compat.curios.CuriosIntegration"),
            Descriptor.of(AbilityIntegrations.ANIMATIONS, "Player Animation Lib", "playeranimator", "com.craisinlord.talkbox.compat.animation.AnimationIntegration"),
            Descriptor.of(AbilityIntegrations.EMBERS_ATLAS, "Ember's Atlas", "embersatlas", "com.craisinlord.talkbox.compat.embers.AtlasIntegration"),
            Descriptor.of(AbilityIntegrations.TEAMS, "Ember's Claims", "embersclaims", "com.craisinlord.talkbox.compat.embers.ClaimsIntegration"),
            Descriptor.of(AbilityIntegrations.TEAMS_AND_CLAIMS, "Ember's Teams and Claims", "embersteamsandclaims", "com.craisinlord.talkbox.compat.embers.TeamsAndClaimsIntegration"),
            Descriptor.of(AbilityIntegrations.CARRY_ON, "Carry On", "carryon", "com.craisinlord.talkbox.compat.carryon.CarryOnIntegration"),
            Descriptor.of(AbilityIntegrations.PATCHOULI, "Patchouli", "patchouli", "com.craisinlord.talkbox.compat.patchouli.PatchouliIntegration"),
            Descriptor.of(AbilityIntegrations.BACKPACKS, "Sophisticated Backpacks", "sophisticatedbackpacks", "com.craisinlord.talkbox.compat.backpacks.BackpacksIntegration"),
            Descriptor.of(AbilityIntegrations.INVENTORIO, "Inventorio", "inventorio", "com.craisinlord.talkbox.compat.inventorio.InventorioIntegration"),
            Descriptor.of(AbilityIntegrations.APOTHEOSIS, "Apotheosis", "apotheosis", "com.craisinlord.talkbox.compat.apotheosis.ApotheosisIntegration"),
            Descriptor.of(AbilityIntegrations.GUARD_VILLAGERS, "Guard Villagers", "guardvillagers", "com.craisinlord.talkbox.compat.guards.GuardsIntegration"),
            Descriptor.of(AbilityIntegrations.COMBAT_ROLL, "Combat Roll", "combat_roll", "com.craisinlord.talkbox.compat.combatroll.CombatRollIntegration"),
            Descriptor.of(AbilityIntegrations.FIGHT_CLUB, "Fight Club", "fight_club", "com.craisinlord.talkbox.compat.fightclub.FightClubIntegration"));

    private NeoForgeIntegrations() {}
}
