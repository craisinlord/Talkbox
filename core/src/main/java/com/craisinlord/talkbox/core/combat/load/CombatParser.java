package com.craisinlord.talkbox.core.combat.load;

import com.craisinlord.talkbox.core.ability.SpellSpec;
import com.craisinlord.talkbox.core.ability.load.AbilityParser;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class CombatParser {
    public static final String KEY = "combat";
    public static final int MAX_FILTER_ENTRIES = 64;
    private static final String[] FIELDS = {
        "role", "side", "weapon", "attack_damage", "attack_speed", "range", "health", "armor", "targets", "avoid", "downed", "projectile",
        "on_attack", AbilityParser.SPELLS, "better_combat", "combat_roll", "fight_club"
    };
    private static final Set<TbId> SHOOTERS = Set.of(CombatSpec.BOW, CombatSpec.CROSSBOW, CombatSpec.TRIDENT);

    private CombatParser() {}

    public static CombatSpec parse(JsonElement json, ParseContext ctx) throws ContentException {
        return parse(json, ctx, LogicReader.REGISTRIES);
    }

    public static CombatSpec parse(JsonElement json, ParseContext ctx, LogicReader logic) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, FIELDS);
        CombatRole role = role(fields.requireString("role"), fields.at("role"));
        CombatSide side = side(fields.optString("side", CombatSide.PLAYER.serializedName()), fields.at("side"));
        TbId weapon = fields.has("weapon") ? JsonFields.parseId(fields.requireString("weapon"), EntityFilter.DEFAULT_NAMESPACE, fields.at("weapon")) : null;
        double damage = bounded(fields, "attack_damage", CombatSpec.DEFAULT_DAMAGE, 0, Double.MAX_VALUE, false);
        double speed = bounded(fields, "attack_speed", CombatSpec.DEFAULT_ATTACK_SPEED, 0, CombatSpec.MAX_ATTACK_SPEED, false);
        double range = bounded(fields, "range", role.defaultRange(), 0, CombatSpec.MAX_RANGE, false);
        double health = bounded(fields, "health", CombatSpec.DEFAULT_HEALTH, 0, CombatSpec.MAX_HEALTH, false);
        double armor = bounded(fields, "armor", CombatSpec.DEFAULT_ARMOR, 0, CombatSpec.MAX_ARMOR, true);
        EntityFilter targets = filter(fields, "targets");
        EntityFilter avoid = filter(fields, "avoid");
        CombatSpec.Downed downed = fields.has("downed") ? downed(fields.get("downed"), fields.at("downed"), logic) : null;
        CombatSpec.Projectile projectile = fields.has("projectile") ? projectile(fields.get("projectile"), fields.at("projectile")) : null;
        TbId onAttack = fields.has("on_attack") ? JsonFields.parseId(fields.requireString("on_attack"), ctx.defaultNamespace(), fields.at("on_attack"))
                : null;
        List<SpellSpec> spells = fields.has(AbilityParser.SPELLS) ? AbilityParser.spells(fields.get(AbilityParser.SPELLS), fields.at(AbilityParser.SPELLS))
                : List.of();
        boolean betterCombat = fields.optBool("better_combat", true);
        boolean combatRoll = fields.optBool("combat_roll", true);
        boolean fightClub = fields.optBool("fight_club", true);
        if (role == CombatRole.CASTER && projectile == null && onAttack == null && spells.isEmpty()) {
            throw fields.at("role").fail("A caster needs \"spells\", a \"projectile\" or an \"on_attack\" event");
        }
        if (projectile != null && role != CombatRole.CASTER) {
            fields.at("projectile").warn("\"projectile\" is only used by casters; this " + role.serializedName() + " ignores it");
        }
        if (role == CombatRole.RANGED && weapon != null && !SHOOTERS.contains(weapon)) {
            fields.at("weapon").warn("A ranged NPC shoots arrows from " + weapon + "; bow, crossbow and trident have their own projectiles");
        }
        for (String entry : targets.entries()) {
            if (avoid.entries().contains(entry)) {
                fields.at("avoid").warn("'" + entry + "' is in both \"targets\" and \"avoid\"; \"avoid\" wins");
            }
        }
        fields.finish();
        return new CombatSpec(role, side, weapon, damage, speed, range, health, armor, targets, avoid, downed, projectile, onAttack, spells,
                betterCombat, combatRoll, fightClub);
    }

    public static CombatRole role(String name, ParseContext ctx) throws ContentException {
        CombatRole role = CombatRole.byName(name);
        if (role == null) {
            throw ctx.fail("Unknown role '" + name + "'; expected one of " + String.join(", ", CombatRole.NAMES));
        }
        return role;
    }

    private static CombatSide side(String name, ParseContext ctx) throws ContentException {
        CombatSide side = CombatSide.byName(name);
        if (side == null) {
            throw ctx.fail("Unknown side '" + name + "'; expected player or hostile");
        }
        return side;
    }

    private static double bounded(JsonFields fields, String key, double fallback, double above, double max, boolean inclusive) throws ContentException {
        double value = fields.optDouble(key, fallback);
        boolean low = inclusive ? value < above : value <= above;
        if (low || value > max || !Double.isFinite(value)) {
            throw fields.at(key).fail("Must be " + (inclusive ? "at least " : "greater than ") + format(above) + " and at most " + format(max)
                    + " but found " + format(value));
        }
        return value;
    }

    private static String format(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e9 ? Long.toString((long) value) : Double.toString(value);
    }

    public static EntityFilter filter(JsonFields fields, String key) throws ContentException {
        return fields.has(key) ? filter(fields.get(key), fields.at(key)) : EntityFilter.NONE;
    }

    public static EntityFilter filter(JsonElement json, ParseContext ctx) throws ContentException {
        List<String> entries = new ArrayList<>();
        if (json.isJsonPrimitive()) {
            entries.add(entry(json, ctx));
        } else {
            JsonArray array = JsonFields.array(json, ctx);
            if (array.size() > MAX_FILTER_ENTRIES) {
                throw ctx.fail("At most " + MAX_FILTER_ENTRIES + " entries");
            }
            for (int i = 0; i < array.size(); i++) {
                entries.add(entry(array.get(i), ctx.at(i)));
            }
        }
        return EntityFilter.of(entries);
    }

    private static String entry(JsonElement json, ParseContext ctx) throws ContentException {
        String raw = JsonFields.asString(json, ctx).trim();
        String id = raw.startsWith(EntityFilter.TAG_PREFIX) ? raw.substring(EntityFilter.TAG_PREFIX.length()) : raw;
        JsonFields.parseId(id, EntityFilter.DEFAULT_NAMESPACE, ctx);
        return raw;
    }

    private static CombatSpec.Downed downed(JsonElement json, ParseContext ctx, LogicReader logic) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            return json.getAsBoolean() ? CombatSpec.Downed.DEFAULT : null;
        }
        JsonFields fields = JsonFields.of(json, ctx, "at", "recover_after", "escape");
        double at = fields.optDouble("at", CombatSpec.Downed.DEFAULT_AT);
        if (!(at > 0) || at >= 1) {
            throw fields.at("at").fail("\"at\" is a share of health between 0 and 1 but found " + at);
        }
        int recover = fields.has("recover_after") ? Durations.ticks(fields.get("recover_after"), fields.at("recover_after"))
                : CombatSpec.Downed.DEFAULT_RECOVER_TICKS;
        CombatSpec.Escape escape = fields.has("escape") ? escape(fields.get("escape"), fields.at("escape"), logic) : null;
        if (escape != null && fields.has("recover_after")) {
            fields.at("recover_after").info("\"recover_after\" is not used when the NPC escapes instead of kneeling");
        }
        fields.finish();
        return new CombatSpec.Downed(at, recover, escape);
    }

    private static CombatSpec.Escape escape(JsonElement json, ParseContext ctx, LogicReader logic) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            return json.getAsBoolean() ? CombatSpec.Escape.DEFAULT : null;
        }
        JsonFields fields = JsonFields.of(json, ctx, "effect", "hide_until", "hide_for");
        String effect = fields.optString("effect", CombatSpec.Escape.SMOKE);
        if (!CombatSpec.Escape.EFFECTS.contains(effect)) {
            throw fields.at("effect").fail("Unknown escape effect '" + effect + "'; expected " + String.join(", ", CombatSpec.Escape.EFFECTS));
        }
        Condition until = fields.has("hide_until") ? logic.condition(fields.get("hide_until"), fields.at("hide_until")) : null;
        int hide = fields.has("hide_for") ? Durations.ticks(fields.get("hide_for"), fields.at("hide_for"))
                : until == null ? CombatSpec.Escape.DEFAULT_HIDE_TICKS : 0;
        fields.finish();
        return new CombatSpec.Escape(effect, until, hide);
    }

    private static CombatSpec.Projectile projectile(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive()) {
            TbId entity = JsonFields.parseId(JsonFields.asString(json, ctx), EntityFilter.DEFAULT_NAMESPACE, ctx);
            return new CombatSpec.Projectile(entity, CombatSpec.Projectile.DEFAULT_SPEED, 0, CombatSpec.Projectile.DEFAULT_COOLDOWN_TICKS);
        }
        JsonFields fields = JsonFields.of(json, ctx, "entity", "speed", "damage", "cooldown");
        TbId entity = JsonFields.parseId(fields.requireString("entity"), EntityFilter.DEFAULT_NAMESPACE, fields.at("entity"));
        double speed = fields.optDouble("speed", CombatSpec.Projectile.DEFAULT_SPEED);
        if (!(speed > 0) || speed > 10) {
            throw fields.at("speed").fail("Projectile speed must be greater than 0 and at most 10");
        }
        double damage = fields.optDouble("damage", 0);
        if (damage < 0 || !Double.isFinite(damage)) {
            throw fields.at("damage").fail("Must be 0 or more");
        }
        int cooldown = fields.has("cooldown") ? Durations.ticks(fields.get("cooldown"), fields.at("cooldown"))
                : CombatSpec.Projectile.DEFAULT_COOLDOWN_TICKS;
        fields.finish();
        return new CombatSpec.Projectile(entity, speed, damage, Math.max(1, cooldown));
    }
}
