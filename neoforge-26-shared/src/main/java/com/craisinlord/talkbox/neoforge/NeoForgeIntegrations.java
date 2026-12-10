package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

public final class NeoForgeIntegrations {
    public static final List<Descriptor> ABILITIES = List.of(
            Descriptor.of(AbilityIntegrations.BETTER_COMBAT, "Better Combat", "bettercombat", "com.craisinlord.talkbox.compat.bettercombat.BetterCombatIntegration"),
            Descriptor.of(AbilityIntegrations.COMBAT_ROLL, "Combat Roll", "combat_roll", "com.craisinlord.talkbox.compat.combatroll.CombatRollIntegration"),
            Descriptor.of(AbilityIntegrations.WAYSTONES, "Waystones", "waystones", "com.craisinlord.talkbox.compat.waystones.WaystonesIntegration"),
            Descriptor.of(AbilityIntegrations.CARRY_ON, "Carry On", "carryon", "com.craisinlord.talkbox.compat.carryon.CarryOnIntegration"),
            Descriptor.of(AbilityIntegrations.ANIMATIONS, "Player Animation Library", "player_animation_library", "com.craisinlord.talkbox.compat.animation.AnimationIntegration"),
            Descriptor.of(AbilityIntegrations.CURIOS, "Curios", "curios", "com.craisinlord.talkbox.compat.curios.CuriosIntegration"),
            Descriptor.of(AbilityIntegrations.BACKPACKS, "Sophisticated Backpacks", "sophisticatedbackpacks", "com.craisinlord.talkbox.compat.backpacks.BackpacksIntegration"),
            Descriptor.of(AbilityIntegrations.GUARD_VILLAGERS, "Guard Villagers", "guardvillagers", "com.craisinlord.talkbox.compat.guards.GuardsIntegration"));

    private NeoForgeIntegrations() {}
}
