package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

public final class NeoForgeMinorIntegrations {
    public static final List<Descriptor> ABILITIES = List.of(
            Descriptor.of(AbilityIntegrations.ICE_AND_FIRE, "Ice and Fire", "iceandfire", "com.craisinlord.talkbox.compat.iceandfire.IceAndFireIntegration"),
            Descriptor.of(AbilityIntegrations.EMBERS_ATLAS, "Ember's Atlas", "embersatlas", "com.craisinlord.talkbox.compat.embers.AtlasIntegration"),
            Descriptor.of(AbilityIntegrations.TEAMS, "Ember's Claims", "embersclaims", "com.craisinlord.talkbox.compat.embers.ClaimsIntegration"),
            Descriptor.of(AbilityIntegrations.PATCHOULI, "Patchouli", "patchouli", "com.craisinlord.talkbox.compat.patchouli.PatchouliIntegration"),
            Descriptor.of(AbilityIntegrations.APOTHEOSIS, "Apotheosis", "apotheosis", "com.craisinlord.talkbox.compat.apotheosis.ApotheosisIntegration"));

    private NeoForgeMinorIntegrations() {}
}
