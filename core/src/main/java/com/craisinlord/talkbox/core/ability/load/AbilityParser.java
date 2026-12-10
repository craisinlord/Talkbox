package com.craisinlord.talkbox.core.ability.load;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.ability.MagicSystem;
import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.ability.PetSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.ability.SpellSpec;
import com.craisinlord.talkbox.core.ability.SpellTarget;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.combat.load.Durations;
import com.craisinlord.talkbox.core.load.parse.ItemParsing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class AbilityParser {
    public static final String MOUNT = "mount";
    public static final String PET = "pet";
    public static final String CURIOS = "curios";
    public static final String SPELLS = "spells";
    public static final String BACKPACK = "backpack";
    public static final String BACK_SLOT = "back";
    public static final int MAX_SPELLS = 16;
    public static final int MAX_CURIOS = 32;
    private static final String MINECRAFT = "minecraft";
    private static final String IRONS = "irons_spellbooks";
    private static final String ICE_AND_FIRE_NAMESPACE = "iceandfire";
    private static final String FAMILIARS_NAMESPACE = "alshanex_familiars";

    private AbilityParser() {}

    public static NpcAbilities npc(JsonFields fields) throws ContentException {
        MountSpec mount = fields.has(MOUNT) ? mount(fields.get(MOUNT), fields.at(MOUNT)) : null;
        PetSpec pet = fields.has(PET) ? pet(fields.get(PET), fields.at(PET)) : null;
        List<CurioSpec> curios = fields.has(CURIOS) ? curios(fields.get(CURIOS), fields.at(CURIOS)) : List.of();
        if (fields.has(BACKPACK)) {
            curios = withBackpack(curios, fields.get(BACKPACK), fields.at(BACKPACK));
        }
        if (mount == null && pet == null && curios.isEmpty()) {
            return NpcAbilities.NONE;
        }
        return new NpcAbilities(mount, pet, curios);
    }

    public static MountSpec mount(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive()) {
            TbId entity = JsonFields.parseId(JsonFields.asString(json, ctx), MINECRAFT, ctx);
            noteMount(entity, ctx);
            return MountSpec.of(entity);
        }
        JsonFields fields = JsonFields.of(json, ctx, "entity", "nbt", "invulnerable", "tame");
        TbId entity = JsonFields.parseId(fields.requireString("entity"), MINECRAFT, fields.at("entity"));
        MountSpec spec = new MountSpec(entity, nbt(fields), fields.optBool("invulnerable", true), fields.optBool("tame", true));
        noteMount(entity, fields.at("entity"));
        fields.finish();
        return spec;
    }

    private static void noteMount(TbId entity, ParseContext ctx) {
        if (ICE_AND_FIRE_NAMESPACE.equals(entity.namespace()) && !AbilityIntegrations.active(AbilityIntegrations.ICE_AND_FIRE)) {
            ctx.info("Ice and Fire is not active, so " + entity + " is ridden like any other mob and does not fly on command");
        }
    }

    public static PetSpec pet(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive()) {
            TbId entity = JsonFields.parseId(JsonFields.asString(json, ctx), MINECRAFT, ctx);
            notePet(entity, ctx);
            return PetSpec.of(entity);
        }
        JsonFields fields = JsonFields.of(json, ctx, "entity", "nbt", "distance", "invulnerable");
        TbId entity = JsonFields.parseId(fields.requireString("entity"), MINECRAFT, fields.at("entity"));
        double distance = fields.optDouble("distance", PetSpec.DEFAULT_DISTANCE);
        if (!(distance > 0) || distance > PetSpec.MAX_DISTANCE) {
            throw fields.at("distance").fail("\"distance\" must be greater than 0 and at most " + (int) PetSpec.MAX_DISTANCE);
        }
        PetSpec spec = new PetSpec(entity, nbt(fields), distance, fields.optBool("invulnerable", true));
        notePet(entity, fields.at("entity"));
        fields.finish();
        return spec;
    }

    private static void notePet(TbId entity, ParseContext ctx) {
        if (FAMILIARS_NAMESPACE.equals(entity.namespace()) && !AbilityIntegrations.active(AbilityIntegrations.FAMILIARS)) {
            ctx.info("Familiars is not active, so this pet only follows the NPC and does not cast");
        }
    }

    private static String nbt(JsonFields fields) throws ContentException {
        if (!fields.has("nbt")) {
            return null;
        }
        JsonElement value = fields.get("nbt");
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String text = value.getAsString().trim();
            if (!text.startsWith("{")) {
                throw fields.at("nbt").fail("\"nbt\" must be an SNBT compound such as \"{Variant:2}\"");
            }
            return text;
        }
        if (value.isJsonObject()) {
            return value.toString();
        }
        throw fields.at("nbt").fail("\"nbt\" must be an SNBT string or an object");
    }

    public static List<CurioSpec> curios(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonObject()) {
            throw ctx.fail("\"curios\" must map Curios slots (ring, necklace, back, ...) to an item or a list of items");
        }
        List<CurioSpec> curios = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            String slot = entry.getKey().trim();
            ParseContext slotCtx = ctx.at(entry.getKey());
            if (slot.isEmpty() || !slot.matches("[a-z0-9_./-]+")) {
                throw slotCtx.fail("Curios slot ids are lower case, like \"ring\" or \"necklace\"");
            }
            JsonElement value = entry.getValue();
            if (value.isJsonArray()) {
                JsonArray array = value.getAsJsonArray();
                for (int i = 0; i < array.size(); i++) {
                    curios.add(new CurioSpec(slot, ItemParsing.stack(array.get(i), slotCtx.at(i))));
                }
            } else {
                curios.add(new CurioSpec(slot, ItemParsing.stack(value, slotCtx)));
            }
        }
        if (curios.size() > MAX_CURIOS) {
            throw ctx.fail("At most " + MAX_CURIOS + " curios");
        }
        if (!curios.isEmpty() && !AbilityIntegrations.active(AbilityIntegrations.CURIOS)) {
            ctx.info("Curios is not active, so these items are not shown");
        }
        return curios;
    }

    private static List<CurioSpec> withBackpack(List<CurioSpec> curios, JsonElement json, ParseContext ctx) throws ContentException {
        if (curios.stream().anyMatch(curio -> BACK_SLOT.equals(curio.slot()))) {
            throw ctx.fail("\"backpack\" and a \"back\" entry in \"curios\" both fill the back slot; keep one");
        }
        List<CurioSpec> all = new ArrayList<>(curios);
        all.add(new CurioSpec(BACK_SLOT, ItemParsing.stack(json, ctx)));
        if (!AbilityIntegrations.active(AbilityIntegrations.CURIOS)) {
            ctx.info("Curios is not active, so the backpack is not shown");
        }
        return List.copyOf(all);
    }

    public static List<SpellSpec> spells(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() > MAX_SPELLS) {
            throw ctx.fail("At most " + MAX_SPELLS + " spells");
        }
        List<SpellSpec> spells = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            spells.add(spell(array.get(i), ctx.at(i)));
        }
        return spells;
    }

    public static SpellSpec spell(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "spell", "glyphs", "level", "cooldown", "target", "range", "health_below");
        SpellCast cast = cast(fields);
        int cooldown = fields.has("cooldown") ? Durations.ticks(fields.get("cooldown"), fields.at("cooldown")) : SpellSpec.DEFAULT_COOLDOWN_TICKS;
        String targetName = fields.optString("target", cast.system() == SpellCast.System.ARS && healing(cast) ? "ally" : "enemy");
        SpellTarget target = SpellTarget.byName(targetName);
        if (target == null) {
            throw fields.at("target").fail("Unknown spell target '" + targetName + "'; expected " + String.join(", ", SpellTarget.NAMES));
        }
        double range = fields.optDouble("range", 0);
        if (range < 0 || range > 64) {
            throw fields.at("range").fail("\"range\" must be between 0 and 64");
        }
        double below = fields.optDouble("health_below", 1);
        if (!(below > 0) || below > 1) {
            throw fields.at("health_below").fail("\"health_below\" is a share of health between 0 and 1");
        }
        if (below < 1 && target == SpellTarget.ENEMY) {
            fields.at("health_below").warn("\"health_below\" is checked on the spell's target; for an enemy target it is the enemy's health");
        }
        fields.finish();
        return new SpellSpec(cast, cooldown, target, range, below);
    }

    public static SpellCast cast(JsonFields fields) throws ContentException {
        boolean iron = fields.has("spell");
        boolean ars = fields.has("glyphs");
        if (iron == ars) {
            throw fields.ctx().fail("A spell needs exactly one of \"spell\" (an Iron's Spells id) and \"glyphs\" (Ars Nouveau glyph ids)");
        }
        int level = fields.optInt("level", 1);
        if (level < 1 || level > SpellCast.MAX_LEVEL) {
            throw fields.at("level").fail("\"level\" must be between 1 and " + SpellCast.MAX_LEVEL);
        }
        if (iron) {
            TbId spell = JsonFields.parseId(fields.requireString("spell"), IRONS, fields.at("spell"));
            if (!AbilityIntegrations.active(AbilityIntegrations.IRONS_SPELLBOOKS)) {
                fields.at("spell").info("Iron's Spells 'n Spellbooks is not active, so this spell is never cast");
            }
            return new SpellCast(SpellCast.System.IRONS, spell, List.of(), level);
        }
        JsonArray array = JsonFields.array(fields.get("glyphs"), fields.at("glyphs"));
        if (array.isEmpty() || array.size() > SpellCast.MAX_GLYPHS) {
            throw fields.at("glyphs").fail("\"glyphs\" needs 1 to " + SpellCast.MAX_GLYPHS + " glyph ids, a form first");
        }
        List<TbId> glyphs = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            String raw = JsonFields.asString(array.get(i), fields.at("glyphs").at(i)).trim();
            TbId id = MagicSystem.glyph(raw, fields.at("glyphs").at(i));
            glyphs.add(id);
        }
        if (!AbilityIntegrations.active(AbilityIntegrations.ARS_NOUVEAU)) {
            fields.at("glyphs").info("Ars Nouveau is not active, so this spell is never cast");
        }
        return new SpellCast(SpellCast.System.ARS, null, glyphs, level);
    }

    private static boolean healing(SpellCast cast) {
        return cast.glyphs().stream().anyMatch(glyph -> glyph.path().equals("glyph_heal"));
    }
}
