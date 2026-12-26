package com.craisinlord.talkbox.core.battle.load;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.battle.logic.StartBattleAction;
import com.craisinlord.talkbox.core.combat.BattleArea;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.core.combat.load.CombatParser;
import com.craisinlord.talkbox.core.combat.load.Durations;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.builtin.ExpressionCondition;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.trigger.TriggerBusy;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerScope;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.craisinlord.talkbox.core.trigger.load.TriggerEventParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

public final class BattleParser {
    public static final String START_KEY = "start";
    public static final int START_EXPIRE_TICKS = 600;
    public static final double MAX_SPREAD = 64;
    public static final double MAX_DELAY_SECONDS = 60;
    public static final double MAX_BOSS_HEALTH_PER_ALLY = 4;
    private static final String[] FIELDS = {
        JsonFields.SCHEMA, FormatChain.FIELD, "id", "start", "if", "where", "arrive", "allies", "max_allies", "boss", "end_when", "time_limit",
        "on_start", "on_win", "on_lose", "on_player_death", "after", "enemies", "enemies_spawn", "boss_health_per_ally"
    };

    private final LogicReader logic;

    public BattleParser(LogicReader logic) {
        this.logic = logic;
    }

    public BattleDefinition parse(TbId id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        if (fields.has("id")) {
            TbId written = JsonFields.parseId(fields.requireString("id"), ctx.defaultNamespace(), fields.at("id"));
            if (!written.equals(id)) {
                fields.at("id").warn("\"id\" is '" + written + "' but the file makes it '" + id + "'; the file path wins");
            }
        }
        Condition when = fields.has("if") ? fields.condition("if", logic) : null;
        TriggerSet start = fields.has(START_KEY) ? start(id, fields.get(START_KEY), when, fields.at(START_KEY)) : null;
        if (start == null && when != null) {
            fields.at("if").warn("\"if\" only gates \"start\"; this battle has no \"start\"");
        }
        int maxAllies = fields.optInt("max_allies", BattleDefinition.DEFAULT_MAX_ALLIES);
        if (maxAllies < 0 || maxAllies > BattleDefinition.MAX_ALLIES) {
            throw fields.at("max_allies").fail("Must be between 0 and " + BattleDefinition.MAX_ALLIES);
        }
        EntityFilter boss = CombatParser.filter(fields, "boss");
        BattleDefinition.EndWhen endWhen = null;
        if (fields.has("end_when")) {
            String name = fields.requireString("end_when");
            endWhen = BattleDefinition.EndWhen.byName(name);
            if (endWhen == null) {
                throw fields.at("end_when").fail("Unknown \"end_when\" '" + name + "'; expected boss_dead, enemies_dead or manual");
            }
            if (endWhen == BattleDefinition.EndWhen.BOSS_DEAD && boss.isEmpty()) {
                throw fields.at("end_when").fail("\"end_when\": \"boss_dead\" needs a \"boss\"");
            }
        }
        BattleDefinition.PlayerDeath death = null;
        if (fields.has("on_player_death")) {
            String name = fields.requireString("on_player_death");
            death = BattleDefinition.PlayerDeath.byName(name);
            if (death == null) {
                throw fields.at("on_player_death").fail("Unknown \"on_player_death\" '" + name + "'; expected hold or retreat");
            }
        }
        BattleDefinition.After after = null;
        if (fields.has("after")) {
            String name = fields.requireString("after");
            after = BattleDefinition.After.byName(name);
            if (after == null) {
                throw fields.at("after").fail("Unknown \"after\" '" + name + "'; expected return_home");
            }
        }
        double perAlly = fields.optDouble("boss_health_per_ally", 0);
        if (perAlly < 0 || perAlly > MAX_BOSS_HEALTH_PER_ALLY) {
            throw fields.at("boss_health_per_ally").fail("Must be between 0 and " + MAX_BOSS_HEALTH_PER_ALLY);
        }
        if (perAlly > 0 && boss.isEmpty()) {
            fields.at("boss_health_per_ally").warn("\"boss_health_per_ally\" has no effect without a \"boss\"");
        }
        BattleDefinition battle = new BattleDefinition(
                id,
                fields.optInt(FormatChain.FIELD, FormatChain.FIRST_FORMAT),
                start,
                fields.has("where") ? where(fields.get("where"), fields.at("where")) : null,
                fields.has("arrive") ? arrive(fields.get("arrive"), fields.at("arrive")) : null,
                fields.has("allies") ? allies(fields.get("allies"), fields.at("allies")) : List.of(),
                maxAllies,
                boss,
                endWhen,
                fields.has("time_limit") ? Durations.ticks(fields.get("time_limit"), fields.at("time_limit")) : 0,
                target(fields, "on_start"),
                target(fields, "on_win"),
                target(fields, "on_lose"),
                death,
                after,
                CombatParser.filter(fields, "enemies"),
                fields.has("enemies_spawn") ? enemies(fields.get("enemies_spawn"), fields.at("enemies_spawn")) : List.of(),
                perAlly);
        fields.finish();
        return battle;
    }

    private static TriggerSet start(TbId battle, JsonElement json, Condition when, ParseContext ctx) throws ContentException {
        TriggerEvent event = TriggerEventParser.parse(json, ctx);
        TriggerDefinition trigger = new TriggerDefinition(START_KEY, true, event, when, false, 0, TriggerDefinition.UNLIMITED_PER_DAY,
                TriggerScope.PLAYER, 0, TriggerBusy.QUEUE, START_EXPIRE_TICKS, 0, null, null, false, null,
                List.of(new StartBattleAction(battle)), 0, false, null);
        return new TriggerSet(startSetId(battle), TriggerSet.CURRENT_FORMAT, List.of(trigger));
    }

    public static TbId startSetId(TbId battle) {
        return TbId.of(battle.namespace(), "battle/" + battle.path());
    }

    private Target target(ContentFields fields, String key) throws ContentException {
        if (!fields.has(key)) {
            return null;
        }
        Target target = fields.optTarget(key);
        if (!(target instanceof Target.Dialogue) && !(target instanceof Target.Sequence)) {
            throw fields.at(key).fail("\"" + key + "\" must be @dialogue:<id>[#node] or @sequence:<id>");
        }
        return target;
    }

    private static BattleDefinition.Where where(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "anchor", "pos", "dimension", "structure", "radius");
        TbId dimension = fields.has("dimension")
                ? JsonFields.parseId(fields.requireString("dimension"), EntityFilter.DEFAULT_NAMESPACE, fields.at("dimension")) : null;
        Vec3 pos = fields.has("pos") ? vec(fields.get("pos"), fields.at("pos")) : null;
        String structure = fields.has("structure") ? structure(fields.requireString("structure").trim(), fields.at("structure")) : null;
        String anchorName = fields.optString("anchor", pos == null ? "player" : "pos");
        BattleDefinition.Anchor anchor;
        switch (anchorName) {
            case "player":
                anchor = BattleDefinition.Anchor.PLAYER;
                if (pos != null) {
                    fields.at("pos").warn("\"pos\" is ignored with \"anchor\": \"player\"");
                }
                break;
            case "pos":
                anchor = BattleDefinition.Anchor.POS;
                if (pos == null) {
                    throw fields.at("pos").fail("\"anchor\": \"pos\" needs \"pos\": [x, y, z]");
                }
                if (structure != null) {
                    throw fields.at("structure").fail("\"structure\" anchors the battle where the player stands in it; it cannot be combined with \"anchor\": \"pos\"");
                }
                break;
            default:
                throw fields.at("anchor").fail("Unknown anchor '" + anchorName + "'; expected player or pos");
        }
        double radius = fields.optDouble("radius", BattleArea.DEFAULT_RADIUS);
        if (!(radius >= BattleArea.MIN_RADIUS) || radius > BattleArea.MAX_RADIUS) {
            throw fields.at("radius").fail("Must be between " + (int) BattleArea.MIN_RADIUS + " and " + (int) BattleArea.MAX_RADIUS);
        }
        fields.finish();
        return new BattleDefinition.Where(anchor, pos, dimension, structure, radius);
    }

    private static String structure(String value, ParseContext ctx) throws ContentException {
        String id = value.startsWith(EntityFilter.TAG_PREFIX) ? value.substring(EntityFilter.TAG_PREFIX.length()) : value;
        if (id.isEmpty()) {
            throw ctx.fail("Expected a structure id or #tag");
        }
        TbId parsed = JsonFields.parseId(id, EntityFilter.DEFAULT_NAMESPACE, ctx);
        return (value.startsWith(EntityFilter.TAG_PREFIX) ? EntityFilter.TAG_PREFIX : "") + parsed;
    }

    private static Vec3 vec(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() != 3) {
            throw ctx.fail("Expected [x, y, z]");
        }
        return new Vec3(JsonFields.asNumber(array.get(0), ctx.at(0)), JsonFields.asNumber(array.get(1), ctx.at(1)),
                JsonFields.asNumber(array.get(2), ctx.at(2)));
    }

    private BattleDefinition.Arrive arrive(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "style", "spread", "delay_each", "sequence");
        String styleName = fields.optString("style", BattleDefinition.ArriveStyle.PORTAL.serializedName());
        BattleDefinition.ArriveStyle style = BattleDefinition.ArriveStyle.byName(styleName);
        if (style == null) {
            throw fields.at("style").fail("Unknown arrival style '" + styleName + "'; expected portal, walk, instant or waystone");
        }
        if (style == BattleDefinition.ArriveStyle.WAYSTONE && !AbilityIntegrations.active(AbilityIntegrations.WAYSTONES)) {
            fields.at("style").info("Waystones is not active, so allies arrive with the waystone effect where they stand");
        }
        double spread = fields.optDouble("spread", BattleDefinition.Arrive.DEFAULT_SPREAD);
        if (spread < 0 || spread > MAX_SPREAD) {
            throw fields.at("spread").fail("Must be between 0 and " + (int) MAX_SPREAD);
        }
        double delay = fields.optDouble("delay_each", BattleDefinition.Arrive.DEFAULT_DELAY_TICKS / (double) Durations.TICKS_PER_SECOND);
        if (delay < 0 || delay > MAX_DELAY_SECONDS) {
            throw fields.at("delay_each").fail("Must be between 0 and " + (int) MAX_DELAY_SECONDS + " seconds");
        }
        Target sequence = target(fields, "sequence");
        fields.finish();
        return new BattleDefinition.Arrive(style, spread, (int) Math.round(delay * Durations.TICKS_PER_SECOND), sequence);
    }

    private List<BattleDefinition.AllyEntry> allies(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        List<BattleDefinition.AllyEntry> allies = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            ContentFields fields = ContentFields.of(array.get(i), at, "npc", "template", "entity", "count", "max", "if", "role");
            Kinded kinded = kinded(fields, true);
            if (kinded.kind() == BattleDefinition.AllyKind.NPC && (fields.has("count") || fields.has("max"))) {
                fields.at("count").warn("An \"npc\" ally is the one real character; \"count\" and \"max\" are ignored. Use \"template\" for copies");
            }
            CombatRole role = fields.has("role") ? CombatParser.role(fields.requireString("role"), fields.at("role")) : null;
            if (role != null && kinded.kind() == BattleDefinition.AllyKind.ENTITY) {
                fields.at("role").warn("\"role\" only applies to Talkbox NPCs; " + kinded.id() + " keeps its own AI");
            }
            allies.add(new BattleDefinition.AllyEntry(kinded.kind(), kinded.id(), count(fields), max(fields),
                    fields.has("if") ? fields.condition("if", logic) : null, role));
            fields.finish();
        }
        return allies;
    }

    private List<BattleDefinition.EnemySpawn> enemies(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        List<BattleDefinition.EnemySpawn> enemies = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            ContentFields fields = ContentFields.of(array.get(i), at, "npc", "entity", "count", "max", "if", "spread");
            Kinded kinded = kinded(fields, false);
            double spread = fields.optDouble("spread", BattleDefinition.Arrive.DEFAULT_SPREAD * 2);
            if (spread < 0 || spread > MAX_SPREAD) {
                throw fields.at("spread").fail("Must be between 0 and " + (int) MAX_SPREAD);
            }
            enemies.add(new BattleDefinition.EnemySpawn(kinded.kind(), kinded.id(), count(fields), max(fields),
                    fields.has("if") ? fields.condition("if", logic) : null, spread));
            fields.finish();
        }
        return enemies;
    }

    private record Kinded(BattleDefinition.AllyKind kind, TbId id) {}

    private static Kinded kinded(ContentFields fields, boolean allowTemplate) throws ContentException {
        List<String> present = new ArrayList<>();
        for (String key : allowTemplate ? List.of("npc", "template", "entity") : List.of("npc", "entity")) {
            if (fields.has(key)) {
                present.add(key);
            }
        }
        if (present.size() != 1) {
            throw fields.ctx().fail("Each entry needs exactly one of " + (allowTemplate ? "\"npc\", \"template\" or \"entity\"" : "\"npc\" or \"entity\""));
        }
        String key = present.get(0);
        if ("entity".equals(key)) {
            TbId type = JsonFields.parseId(fields.requireString(key), EntityFilter.DEFAULT_NAMESPACE, fields.at(key));
            if (type.equals(TbId.talkbox("npc"))) {
                throw fields.at(key).fail("Use \"npc\" or \"template\" with an NPC id instead of the talkbox:npc entity");
            }
            return new Kinded(BattleDefinition.AllyKind.ENTITY, type);
        }
        TbId npc = JsonFields.parseId(fields.requireString(key), fields.ctx().defaultNamespace(), fields.at(key));
        return new Kinded("npc".equals(key) ? (allowTemplate ? BattleDefinition.AllyKind.NPC : BattleDefinition.AllyKind.TEMPLATE)
                : BattleDefinition.AllyKind.TEMPLATE, npc);
    }

    private static BattleDefinition.Count count(ContentFields fields) throws ContentException {
        if (!fields.has("count")) {
            return BattleDefinition.Count.ONE;
        }
        JsonElement value = fields.get("count");
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            int fixed = JsonFields.asInt(value, 0, BattleDefinition.MAX_ENEMIES, fields.at("count"));
            return new BattleDefinition.Count(fixed, null);
        }
        String source = JsonFields.asString(value, fields.at("count"));
        return new BattleDefinition.Count(0, ExpressionCondition.compile(source, fields.at("count")));
    }

    private static int max(ContentFields fields) throws ContentException {
        if (!fields.has("max")) {
            return 0;
        }
        return JsonFields.asInt(fields.get("max"), 1, BattleDefinition.MAX_ENEMIES, fields.at("max"));
    }
}
