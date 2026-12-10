package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

public final class FabricIntegrations {
    public static final List<Descriptor> ABILITIES = List.of(
            Descriptor.of(AbilityIntegrations.BETTER_COMBAT, "Better Combat", "bettercombat", "com.craisinlord.talkbox.compat.bettercombat.BetterCombatIntegration"),
            Descriptor.of(AbilityIntegrations.COMBAT_ROLL, "Combat Roll", "combat_roll", "com.craisinlord.talkbox.compat.combatroll.CombatRollIntegration"),
            Descriptor.of(AbilityIntegrations.WAYSTONES, "Waystones", "waystones", "com.craisinlord.talkbox.compat.waystones.WaystonesIntegration"),
            Descriptor.of(AbilityIntegrations.CARRY_ON, "Carry On", "carryon", "com.craisinlord.talkbox.compat.carryon.CarryOnIntegration"),
            Descriptor.of(AbilityIntegrations.ANIMATIONS, "Player Animation Library", "player_animation_library", "com.craisinlord.talkbox.compat.animation.AnimationIntegration"));

    private FabricIntegrations() {}
}
