package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveFactory;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveJson;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class QuestParser {
    public static final Set<String> KNOWN_FIELDS = Set.of(
            JsonFields.SCHEMA, "format", "title", "description", "category", "icon", "giver", "turn_in", "requires", "prerequisites",
            "stages", "rewards", "choose_one", "repeatable", "fail_when", "fail_if", "time_limit", "hidden_until_started",
            "auto_complete", "track_on_start", "on_fail", "retry", "abandonable", "on_abandon");

    private QuestParser() {}

    public static QuestDefinition parse(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        return parse(id, json, ctx, QuestObjectives.TYPES);
    }

    public static QuestDefinition parse(TbId id, JsonObject json, ParseContext ctx, Registry<ObjectiveFactory> objectiveTypes)
            throws ContentException {
        int format = parseFormat(json, ctx);
        for (String field : json.keySet()) {
            if (!KNOWN_FIELDS.contains(field)) {
                ctx.at(field).warn("Unknown quest field '" + field + "'");
            }
        }
        String ns = ctx.defaultNamespace();
        if (!json.has("title")) {
            throw JsonFields.missing("title", ctx);
        }
        TextSource title = ObjectiveJson.text(json.get("title"), ctx.at("title"));
        TbId giver = JsonFields.optId(json, "giver", ns, ctx);
        TbId turnIn = JsonFields.optId(json, "turn_in", ns, ctx);
        JsonArray stageArray = JsonFields.optArray(json, "stages", ctx);
        if (stageArray == null) {
            throw JsonFields.missing("stages", ctx);
        }
        List<QuestStage> stages = new StageParser(objectiveTypes).parseStages(stageArray, ctx.at("stages"));
        TimeLimit timeLimit = parseTimeLimit(json, ctx);
        Condition failWhen = parseFailIf(json, ctx);
        return new QuestDefinition(
                format,
                id,
                title,
                ObjectiveJson.optText(json, "description", TextSource.EMPTY, ctx),
                JsonFields.optString(json, "category", QuestDefinition.DEFAULT_CATEGORY, ctx),
                JsonFields.optId(json, "icon", QuestObjectives.MINECRAFT, ctx),
                giver,
                turnIn != null ? turnIn : giver,
                parseRequires(json, ctx),
                LogicParsing.parseCondition(json.get("prerequisites"), ctx.at("prerequisites")),
                stages,
                LogicParsing.parseActions(json.get("rewards"), ctx.at("rewards")),
                RewardParser.parseGroups(JsonFields.optArray(json, "choose_one", ctx), ctx.at("choose_one")),
                parseRepeat(json.get("repeatable"), ctx.at("repeatable")),
                failWhen,
                timeLimit,
                JsonFields.optBool(json, "hidden_until_started", false, ctx),
                JsonFields.optBool(json, "auto_complete", false, ctx),
                JsonFields.optBool(json, "track_on_start", true, ctx),
                LogicParsing.parseActions(json.get("on_fail"), ctx.at("on_fail")),
                JsonFields.optBool(json, "retry", true, ctx),
                JsonFields.optBool(json, "abandonable", true, ctx),
                LogicParsing.parseActions(json.get("on_abandon"), ctx.at("on_abandon")));
    }

    static TimeLimit parseTimeLimit(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement element = json.get("time_limit");
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber() && element.getAsLong() == 0) {
            return null;
        }
        return QuestDuration.parseLimit(element, ctx.at("time_limit"));
    }

    static Condition parseFailIf(JsonObject json, ParseContext ctx) throws ContentException {
        if (json.has("fail_if") && json.has("fail_when")) {
            throw ctx.at("fail_when").fail("Use either \"fail_if\" or \"fail_when\", not both");
        }
        String field = json.has("fail_if") ? "fail_if" : json.has("fail_when") ? "fail_when" : null;
        return field == null ? null : LogicParsing.parseCondition(json.get(field), ctx.at(field));
    }

    static String key(JsonObject json, String field, ParseContext ctx) throws ContentException {
        String key = JsonFields.requireString(json, field, ctx);
        if (!TbId.isValidPath(key) || key.indexOf('/') >= 0) {
            throw ctx.at(field).fail("Invalid key '" + key + "' (use a-z, 0-9, _, - and .)");
        }
        return key;
    }

    private static int parseFormat(JsonObject json, ParseContext ctx) throws ContentException {
        if (!json.has("format")) {
            ctx.warn("Missing \"format\"; assuming " + QuestDefinition.CURRENT_FORMAT);
            return QuestDefinition.CURRENT_FORMAT;
        }
        int format = JsonFields.optInt(json, "format", QuestDefinition.CURRENT_FORMAT, ctx);
        if (format < 1) {
            throw ctx.at("format").fail("Invalid format " + format);
        }
        if (format > QuestDefinition.CURRENT_FORMAT) {
            throw ctx.at("format").fail("Quest format " + format + " is newer than supported (" + QuestDefinition.CURRENT_FORMAT + ")");
        }
        return format;
    }

    private static List<TbId> parseRequires(JsonObject json, ParseContext ctx) throws ContentException {
        List<TbId> result = new ArrayList<>();
        JsonElement element = json.get("requires");
        if (element == null || element.isJsonNull()) {
            return result;
        }
        ParseContext at = ctx.at("requires");
        if (JsonFields.isString(element)) {
            result.add(JsonFields.parseId(element.getAsString(), ctx.defaultNamespace(), at));
            return result;
        }
        if (!element.isJsonArray()) {
            throw at.fail("Expected a quest id or a list of quest ids");
        }
        Set<TbId> seen = new HashSet<>();
        JsonArray array = element.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            if (!JsonFields.isString(array.get(i))) {
                throw at.at(i).fail("Expected a quest id");
            }
            TbId required = JsonFields.parseId(array.get(i).getAsString(), ctx.defaultNamespace(), at.at(i));
            if (seen.add(required)) {
                result.add(required);
            }
        }
        return result;
    }

    static Repeatability parseRepeat(JsonElement element, ParseContext ctx) throws ContentException {
        if (element == null || element.isJsonNull()) {
            return Repeatability.NEVER;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
            return element.getAsBoolean() ? Repeatability.ALWAYS : Repeatability.NEVER;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            JsonFields.warnUnknown(obj, ctx, List.of("cooldown", "clock", "reset_hour", "limit"));
            QuestClock clock = QuestDuration.parseClock(obj, ctx);
            Repeatability base = obj.has("cooldown") ? parseCooldown(obj.get("cooldown"), clock, ctx.at("cooldown")) : Repeatability.ALWAYS;
            int hour = JsonFields.optInt(obj, "reset_hour", 0, ctx);
            if (hour < 0 || hour > Repeatability.MAX_RESET_HOUR) {
                throw ctx.at("reset_hour").fail("reset_hour must be between 0 and 23 (UTC)");
            }
            if (obj.has("reset_hour") && clock != QuestClock.REAL) {
                ctx.at("reset_hour").warn("reset_hour only applies to \"clock\": \"real\"");
            }
            int limit = JsonFields.optInt(obj, "limit", 0, ctx);
            if (limit < 0) {
                throw ctx.at("limit").fail("limit must not be negative");
            }
            return base.withClock(clock, clock == QuestClock.REAL ? hour : 0).withLimit(limit);
        }
        return parseCooldown(element, QuestClock.GAME, ctx);
    }

    private static Repeatability parseCooldown(JsonElement element, QuestClock clock, ParseContext ctx) throws ContentException {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            long amount = QuestDuration.amount(element, clock, ctx);
            return amount == 0 ? Repeatability.ALWAYS : Repeatability.everyTicks(amount);
        }
        if (JsonFields.isString(element)) {
            String name = element.getAsString();
            Optional<Repeatability.Cooldown> named = Repeatability.Cooldown.byName(name).filter(c -> c != Repeatability.Cooldown.TICKS);
            if (named.isPresent()) {
                return new Repeatability(true, named.get(), 0);
            }
            long amount = QuestDuration.parse(name, clock);
            if (amount < 0) {
                throw ctx.fail("Unknown cooldown '" + name + "' (none, daily, weekly, a tick count or a duration like \"12h\")");
            }
            return amount == 0 ? Repeatability.ALWAYS : Repeatability.everyTicks(amount);
        }
        throw ctx.fail("Expected true/false, a cooldown name, a tick count or {\"cooldown\": ...}");
    }
}
