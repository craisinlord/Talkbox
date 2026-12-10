package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

public final class FabricMinorIntegrations {
    public static final List<Descriptor> ABILITIES = List.of(
            Descriptor.of(AbilityIntegrations.EMBERS_ATLAS, "Ember's Atlas", "embersatlas", "com.craisinlord.talkbox.compat.embers.AtlasIntegration"),
            Descriptor.of(AbilityIntegrations.TEAMS, "Ember's Claims", "embersclaims", "com.craisinlord.talkbox.compat.embers.ClaimsIntegration"),
            Descriptor.of(AbilityIntegrations.PATCHOULI, "Patchouli", "patchouli", "com.craisinlord.talkbox.compat.patchouli.PatchouliIntegration"),
            Descriptor.of(AbilityIntegrations.GUARD_VILLAGERS, "Guard Villagers", "guardvillagers", "com.craisinlord.talkbox.compat.guards.GuardsIntegration"));

    private FabricMinorIntegrations() {}
}
