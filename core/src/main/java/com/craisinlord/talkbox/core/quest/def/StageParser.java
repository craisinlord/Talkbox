package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveFactory;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveJson;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveLogic;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class StageParser {
    static final Set<String> STAGE_FIELDS = Set.of("key", "journal", "objectives", "order", "sequential", "on_complete", "next", "final",
            "groups", "fail_if", "fail_when", "time_limit", "on_fail");
    private final Registry<ObjectiveFactory> objectiveTypes;
    private final Set<String> objectiveKeys = new HashSet<>();

    StageParser(Registry<ObjectiveFactory> objectiveTypes) {
        this.objectiveTypes = objectiveTypes;
    }

    List<QuestStage> parseStages(JsonArray array, ParseContext ctx) throws ContentException {
        if (array.isEmpty()) {
            throw ctx.fail("A quest needs at least one stage");
        }
        List<QuestStage> stages = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            QuestStage stage = parseStage(JsonFields.object(array.get(i), at), at);
            if (!keys.add(stage.key())) {
                throw at.at("key").fail("Duplicate stage key '" + stage.key() + "'");
            }
            stages.add(stage);
        }
        for (int i = 0; i < stages.size(); i++) {
            List<StageBranch> branches = stages.get(i).next();
            for (int j = 0; j < branches.size(); j++) {
                StageBranch branch = branches.get(j);
                if (!branch.completesQuest() && !keys.contains(branch.stage())) {
                    throw ctx.at(i).at("next").at(j).fail("Unknown stage '" + branch.stage() + "'");
                }
            }
        }
        return stages;
    }

    private QuestStage parseStage(JsonObject json, ParseContext ctx) throws ContentException {
        for (String field : json.keySet()) {
            if (!STAGE_FIELDS.contains(field)) {
                ctx.at(field).warn("Unknown stage field '" + field + "'");
            }
        }
        String key = QuestParser.key(json, "key", ctx);
        TextSource journal = ObjectiveJson.optText(json, "journal", TextSource.EMPTY, ctx);
        List<ObjectiveGroup> groups = parseGroups(JsonFields.optArray(json, "groups", ctx), ctx.at("groups"));
        List<ObjectiveDefinition> objectives = new ArrayList<>();
        JsonArray objectiveArray = JsonFields.optArray(json, "objectives", ctx);
        if (objectiveArray != null) {
            ParseContext list = ctx.at("objectives");
            for (int i = 0; i < objectiveArray.size(); i++) {
                ParseContext at = list.at(i);
                ObjectiveDefinition objective = parseObjective(JsonFields.object(objectiveArray.get(i), at), at);
                if (!objectiveKeys.add(objective.key())) {
                    throw at.at("key").fail("Duplicate objective key '" + objective.key() + "' (keys are unique per quest)");
                }
                if (objective.grouped() && groups.stream().noneMatch(g -> g.key().equals(objective.group()))) {
                    throw at.at("group").fail("Unknown group '" + objective.group() + "' (declare it in this stage's \"groups\")");
                }
                objectives.add(objective);
            }
        }
        for (int i = 0; i < groups.size(); i++) {
            ObjectiveGroup group = groups.get(i);
            long members = objectives.stream().filter(o -> group.key().equals(o.group())).count();
            if (members < group.need()) {
                throw ctx.at("groups").at(i).at("need").fail("Group '" + group.key() + "' needs " + group.need() + " but has " + members
                        + " objective" + (members == 1 ? "" : "s"));
            }
        }
        return new QuestStage(
                key,
                journal,
                objectives,
                parseOrder(json, ctx),
                LogicParsing.parseActions(json.get("on_complete"), ctx.at("on_complete")),
                parseBranches(json.get("next"), ctx.at("next")),
                JsonFields.optBool(json, "final", false, ctx),
                groups,
                QuestParser.parseFailIf(json, ctx),
                QuestParser.parseTimeLimit(json, ctx),
                LogicParsing.parseActions(json.get("on_fail"), ctx.at("on_fail")));
    }

    private List<ObjectiveGroup> parseGroups(JsonArray array, ParseContext ctx) throws ContentException {
        List<ObjectiveGroup> groups = new ArrayList<>();
        if (array == null) {
            return groups;
        }
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            JsonObject json = JsonFields.object(array.get(i), at);
            JsonFields.warnUnknown(json, at, List.of("key", "need", "label"));
            String key = QuestParser.key(json, "key", at);
            if (!keys.add(key)) {
                throw at.at("key").fail("Duplicate group key '" + key + "'");
            }
            int need = JsonFields.optInt(json, "need", 1, at);
            if (need < 1) {
                throw at.at("need").fail("need must be at least 1");
            }
            groups.add(new ObjectiveGroup(key, ObjectiveJson.optText(json, "label", null, at), need));
        }
        return groups;
    }

    private StageOrder parseOrder(JsonObject json, ParseContext ctx) throws ContentException {
        if (json.has("sequential")) {
            return JsonFields.optBool(json, "sequential", false, ctx) ? StageOrder.SEQUENTIAL : StageOrder.ANY_ORDER;
        }
        String name = JsonFields.optString(json, "order", null, ctx);
        if (name == null) {
            return StageOrder.ANY_ORDER;
        }
        return StageOrder.byName(name).orElseThrow(() -> ctx.at("order").fail("Unknown order '" + name + "' (any_order or sequential)"));
    }

    private List<StageBranch> parseBranches(JsonElement element, ParseContext ctx) throws ContentException {
        List<StageBranch> branches = new ArrayList<>();
        if (element == null || element.isJsonNull()) {
            return branches;
        }
        if (JsonFields.isString(element)) {
            branches.add(StageBranch.toStage(Condition.ALWAYS, element.getAsString()));
            return branches;
        }
        if (!element.isJsonArray()) {
            throw ctx.fail("Expected a stage key or a list of branches");
        }
        JsonArray array = element.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            JsonObject branch = JsonFields.object(array.get(i), at);
            Condition when = LogicParsing.parseCondition(branch.get("if"), at.at("if"));
            boolean complete = JsonFields.optBool(branch, "complete", false, at);
            String stage = JsonFields.optString(branch, "stage", null, at);
            if (complete == (stage != null)) {
                throw at.fail("A branch needs exactly one of \"stage\" or \"complete\": true");
            }
            branches.add(complete ? StageBranch.completeQuest(when) : StageBranch.toStage(when, stage));
        }
        return branches;
    }

    private ObjectiveDefinition parseObjective(JsonObject json, ParseContext ctx) throws ContentException {
        String key = QuestParser.key(json, "key", ctx);
        TbId type = JsonFields.requireId(json, "type", TbId.DEFAULT_NAMESPACE, ctx);
        ObjectiveFactory factory = objectiveTypes.get(type)
                .orElseThrow(() -> ctx.at("type").fail("Unknown objective type '" + type + "'"));
        int required = json.has("count")
                ? JsonFields.optInt(json, "count", 1, ctx)
                : JsonFields.optInt(json, "required", 1, ctx);
        if (required < 1) {
            throw ctx.at(json.has("count") ? "count" : "required").fail("Count must be at least 1");
        }
        ObjectiveLogic logic = factory.parse(json, ctx);
        TextSource label = ObjectiveJson.optText(json, "label", null, ctx);
        if (label == null) {
            label = TextSource.translated(
                    "talkbox.objective." + type.namespace() + "." + type.path().replace('/', '.'),
                    logic.describe() + " {progress}/{required}");
        }
        List<Action> bonus = LogicParsing.parseActions(json.get("bonus"), ctx.at("bonus"));
        boolean optional = JsonFields.optBool(json, "optional", !bonus.isEmpty(), ctx);
        if (!bonus.isEmpty() && !optional) {
            ctx.at("bonus").warn("\"bonus\" on a required objective is always granted; put it in the quest rewards or make it optional");
        }
        String group = JsonFields.optString(json, "group", null, ctx);
        if (group != null && optional) {
            throw ctx.at("group").fail("A grouped objective cannot be optional or have a bonus");
        }
        WaypointSpec waypoint = json.has("waypoint") ? parseWaypoint(json.get("waypoint"), ctx.at("waypoint")) : null;
        return new ObjectiveDefinition(key, type, label, required, optional, logic, group, bonus, waypoint);
    }

    static WaypointSpec parseWaypoint(JsonElement element, ParseContext ctx) throws ContentException {
        String ns = ctx.defaultNamespace();
        if (JsonFields.isString(element)) {
            return WaypointSpec.npc(JsonFields.parseId(element.getAsString(), ns, ctx));
        }
        if (element.isJsonArray()) {
            return WaypointSpec.at(PlaceParser.position(element, ctx), null);
        }
        JsonObject obj = JsonFields.object(element, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("pos", "dimension", "npc", "label"));
        TbId npc = JsonFields.optId(obj, "npc", ns, ctx);
        Vec3 pos = obj.has("pos") ? PlaceParser.position(obj.get("pos"), ctx.at("pos")) : null;
        if (npc == null && pos == null) {
            throw ctx.fail("A waypoint needs \"pos\" or \"npc\"");
        }
        TbId dimension = JsonFields.optId(obj, "dimension", QuestObjectives.MINECRAFT, ctx);
        return new WaypointSpec(pos, dimension, npc, ObjectiveJson.optText(obj, "label", null, ctx));
    }
}
