package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.integration.Integrations;

public final class AbilityIntegrations {
    public static final String ICE_AND_FIRE = "iceandfire";
    public static final String IRONS_SPELLBOOKS = "irons_spellbooks";
    public static final String ARS_NOUVEAU = "ars_nouveau";
    public static final String BETTER_COMBAT = "bettercombat";
    public static final String CREATE = "create";
    public static final String AERONAUTICS = "aeronautics";
    public static final String FAMILIARS = "familiars";
    public static final String WAYSTONES = "waystones";
    public static final String CURIOS = "curios";
    public static final String PATCHOULI = "patchouli";
    public static final String TEAMS = "embersclaims";
    public static final String TEAMS_AND_CLAIMS = "embersteamsandclaims";
    public static final String EMBERS_ATLAS = "embersatlas";
    public static final String CARRY_ON = "carryon";
    public static final String BACKPACKS = "sophisticatedbackpacks";
    public static final String INVENTORIO = "inventorio";
    public static final String ANIMATIONS = "playeranimator";
    public static final String APOTHEOSIS = "apotheosis";
    public static final String GUARD_VILLAGERS = "guardvillagers";
    public static final String COMBAT_ROLL = "combat_roll";
    public static final String FIGHT_CLUB = "fight_club";

    private AbilityIntegrations() {}

    public static boolean active(String id) {
        return Integrations.GLOBAL.isActive(id);
    }
}
