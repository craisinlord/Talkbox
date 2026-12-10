package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;

public enum MagicSystem {
    IRONS("irons_spellbooks", AbilityIntegrations.IRONS_SPELLBOOKS, "Iron's Spells 'n Spellbooks"),
    ARS("ars_nouveau", AbilityIntegrations.ARS_NOUVEAU, "Ars Nouveau");

    private final String serializedName;
    private final String integration;
    private final String displayName;

    MagicSystem(String serializedName, String integration, String displayName) {
        this.serializedName = serializedName;
        this.integration = integration;
        this.displayName = displayName;
    }

    public String serializedName() {
        return serializedName;
    }

    public String displayName() {
        return displayName;
    }

    public boolean active() {
        return AbilityIntegrations.active(integration);
    }

    public void noteInactive(ParseContext ctx) {
        if (!active()) {
            ctx.info(displayName + " is not active, so this does nothing");
        }
    }

    public static MagicSystem byName(String name) {
        for (MagicSystem system : values()) {
            if (system.serializedName.equals(name)) {
                return system;
            }
        }
        return null;
    }

    public static MagicSystem parse(String name, ParseContext ctx) throws ContentException {
        MagicSystem system = byName(name);
        if (system == null) {
            throw ctx.fail("Unknown magic mod '" + name + "'; use irons_spellbooks or ars_nouveau");
        }
        return system;
    }

    public static TbId glyph(String raw, ParseContext ctx) throws ContentException {
        return JsonFields.parseId(raw.contains(":") || raw.startsWith("glyph_") ? raw : "glyph_" + raw, ARS.serializedName, ctx);
    }

    public static TbId spell(String raw, ParseContext ctx) throws ContentException {
        return JsonFields.parseId(raw, IRONS.serializedName, ctx);
    }
}
