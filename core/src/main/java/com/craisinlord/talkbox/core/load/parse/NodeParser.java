package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.addon.AddonNode;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.api.node.NodeTypeParser;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class NodeParser {
    static final int TICKS_PER_SECOND = 20;
    static final List<String> TYPES = List.of("lines", "choice", "branch", "action", "call", "hand_in", "input", "gift", "jump", "end");
    static final int MAX_GIFT_COUNT = 64;
    private static final Map<String, Node.LineMode> MODES = modes();

    private final LogicReader logic;
    private final LineParser lines;
    private final ChoiceParser choices;

    NodeParser(LogicReader logic, CueParser cues) {
        this.logic = logic;
        this.lines = new LineParser(logic, cues);
        this.choices = new ChoiceParser(logic);
    }

    Node parse(String id, JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonArray() || json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return new Node.Lines(id, lines.parseAll(json, null, ctx.at("lines")), Node.LineMode.ALL, List.of(), null);
        }
        if (!json.isJsonObject()) {
            throw ctx.fail("A node must be an object, a list of lines, or a single line");
        }
        JsonElement typeElement = json.getAsJsonObject().get("type");
        String type = typeElement == null || typeElement.isJsonNull() ? "lines" : ContentFields.asString(typeElement, ctx.at("type"));
        switch (type) {
            case "lines":
                return linesNode(id, json, ctx);
            case "choice":
                return choiceNode(id, json, ctx);
            case "branch":
                return branchNode(id, json, ctx);
            case "action":
                return actionNode(id, json, ctx);
            case "call":
                return callNode(id, json, ctx);
            case "hand_in":
                return handInNode(id, json, ctx);
            case "input":
                return inputNode(id, json, ctx);
            case "gift":
                return giftNode(id, json, ctx);
            case "jump":
                return jumpNode(id, json, ctx);
            case "end":
                return endNode(id, json, ctx);
            default:
                TbId addon = type.indexOf(':') > 0 ? TbId.tryParse(type, TbId.DEFAULT_NAMESPACE) : null;
                if (addon != null && !addon.namespace().equals(TbId.DEFAULT_NAMESPACE)) {
                    return addonNode(id, addon, json.getAsJsonObject(), ctx);
                }
                String suggestion = Suggestions.closest(type, TYPES);
                throw ctx.at("type").fail("Unknown node type '" + type + "'" + (suggestion == null ? "; expected one of " + TYPES : " (did you mean '" + suggestion + "'?)"));
        }
    }

    private static Node addonNode(String id, TbId type, JsonObject json, ParseContext ctx) throws ContentException {
        Optional<NodeTypeParser> parser = AddonTypes.NODES.get(type);
        if (parser.isPresent()) {
            return AddonNode.parse(id, type, parser.get(), json, ctx);
        }
        Target missing = AddonNode.ifMissing(json, ctx);
        if (missing == null) {
            throw ctx.at("type").fail("Unknown node type '" + type + "'; is the mod '" + type.namespace() + "' installed? (\""
                    + AddonNode.IF_MISSING + "\" gives the node somewhere to go without it)");
        }
        ctx.at("type").info("Node type '" + type + "' is not available; the node goes to " + missing);
        return new Node.Jump(id, missing);
    }

    private Node linesNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "lines", "speaker", "mode", "actions", "then");
        TbId speaker = fields.optId("speaker");
        Node.Lines node = new Node.Lines(
                id,
                lines.parseAll(fields.require("lines"), speaker, fields.at("lines")),
                mode(fields),
                fields.actions("actions", logic),
                fields.optTarget("then"));
        if (node.lines().isEmpty()) {
            throw fields.at("lines").fail("A lines node needs at least one line");
        }
        fields.finish();
        return node;
    }

    private Node choiceNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "prompt", "speaker", "choices", "timeout", "on_timeout", "actions");
        double timeout = fields.optDouble("timeout", 0);
        if (timeout < 0) {
            throw fields.at("timeout").fail("Timeout must be 0 or more seconds");
        }
        Target onTimeout = fields.optTarget("on_timeout");
        if (timeout > 0 && onTimeout == null) {
            throw fields.ctx().fail("A timed choice needs \"on_timeout\"");
        }
        if (timeout == 0 && onTimeout != null) {
            fields.at("on_timeout").warn("\"on_timeout\" has no effect without \"timeout\"");
        }
        Node.Choices node = new Node.Choices(
                id,
                fields.optText("prompt"),
                fields.optId("speaker"),
                choices.parseAll(fields.require("choices"), fields.at("choices")),
                (int) Math.min(Integer.MAX_VALUE, Math.round(timeout * TICKS_PER_SECOND)),
                onTimeout,
                fields.actions("actions", logic));
        if (node.choices().isEmpty()) {
            throw fields.at("choices").fail("A choice node needs at least one choice");
        }
        fields.finish();
        return node;
    }

    private Node branchNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "branches", "else");
        JsonElement branchesJson = fields.require("branches");
        if (!branchesJson.isJsonArray() || branchesJson.getAsJsonArray().isEmpty()) {
            throw fields.at("branches").fail("\"branches\" must be a non-empty list of {\"if\": ..., \"goto\": ...}");
        }
        JsonArray array = branchesJson.getAsJsonArray();
        List<Node.Branch> branches = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            ContentFields branch = ContentFields.of(array.get(i), fields.at("branches").at(i), "if", "goto");
            branch.require("if");
            branches.add(new Node.Branch(branch.condition("if", logic), branch.requireTarget("goto")));
            branch.finish();
        }
        Node.BranchNode node = new Node.BranchNode(id, branches, fields.optTarget("else"));
        fields.finish();
        return node;
    }

    private Node actionNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "actions", "then");
        fields.require("actions");
        Node.ActionNode node = new Node.ActionNode(id, fields.actions("actions", logic), fields.optTarget("then"));
        if (node.actions().isEmpty()) {
            fields.at("actions").warn("Action node has no actions");
        }
        fields.finish();
        return node;
    }

    private Node callNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "dialogue", "node", "then");
        String reference = fields.requireString("dialogue");
        String node = fields.optString("node");
        int hash = reference.indexOf('#');
        if (hash >= 0) {
            if (node != null) {
                throw fields.at("node").fail("Give the node either in \"dialogue\" (after #) or in \"node\", not both");
            }
            node = reference.substring(hash + 1);
            reference = reference.substring(0, hash);
        }
        if (node != null) {
            Keys.requireValid(node, "node name", fields.at("node"));
        }
        Node.Call call = new Node.Call(id, ContentFields.parseId(reference, fields.at("dialogue")), node, fields.optTarget("then"));
        fields.finish();
        return call;
    }

    private Node handInNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "prompt", "item", "items", "count", "consume", "on_success", "on_cancel");
        boolean single = fields.has("item");
        if (single == fields.has("items")) {
            throw ctx.fail("Give exactly one of \"item\" or \"items\"");
        }
        if (!single && fields.has("count")) {
            throw fields.at("count").fail("\"count\" belongs on each entry of \"items\"");
        }
        List<ItemTake> items = single ? List.of(singleHandIn(fields)) : handInItems(fields.require("items"), fields.at("items"));
        Node.HandIn node = new Node.HandIn(
                id,
                fields.optText("prompt"),
                items,
                fields.optBool("consume", true),
                fields.requireTarget("on_success"),
                fields.optTarget("on_cancel"));
        fields.finish();
        return node;
    }

    private static ItemTake singleHandIn(ContentFields fields) throws ContentException {
        int count = fields.optInt("count", 1);
        if (count < 1) {
            throw fields.at("count").fail("Count must be at least 1");
        }
        return new ItemTake(ItemParsing.matcher(fields.require("item"), fields.at("item")), count);
    }

    private static List<ItemTake> handInItems(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonArray() || json.getAsJsonArray().isEmpty()) {
            throw ctx.fail("\"items\" must be a non-empty list of {\"item\": ..., \"count\": ...}");
        }
        JsonArray array = json.getAsJsonArray();
        if (array.size() > NetLimits.MAX_HAND_IN_ITEMS) {
            throw ctx.fail("A hand_in can ask for at most " + NetLimits.MAX_HAND_IN_ITEMS + " items");
        }
        List<ItemTake> items = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            items.add(handInItem(array.get(i), ctx.at(i)));
        }
        return items;
    }

    private static ItemTake handInItem(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return new ItemTake(ItemParsing.matcher(json, ctx), 1);
        }
        ContentFields entry = ContentFields.of(json, ctx, "item", "tag", "components", "count");
        int count = entry.optInt("count", 1);
        if (count < 1) {
            throw entry.at("count").fail("Count must be at least 1");
        }
        ItemMatcher matcher;
        if (entry.has("tag") || entry.has("components")) {
            JsonObject spec = entry.json().deepCopy();
            spec.remove("count");
            matcher = ItemParsing.matcher(spec, ctx);
        } else {
            matcher = ItemParsing.matcher(entry.require("item"), entry.at("item"));
        }
        entry.finish();
        return new ItemTake(matcher, count);
    }

    private Node inputNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "prompt", "variable", "max_length", "validate", "then", "on_invalid");
        String variable = fields.requireString("variable");
        try {
            VariableRef.parse(variable, VariableScope.PLAYER);
        } catch (IllegalArgumentException e) {
            throw fields.at("variable").fail(e.getMessage());
        }
        int maxLength = fields.optInt("max_length", 32);
        if (maxLength < 1) {
            throw fields.at("max_length").fail("max_length must be at least 1");
        }
        Node.Input node = new Node.Input(
                id,
                fields.optText("prompt"),
                variable,
                maxLength,
                fields.has("validate") ? fields.condition("validate", logic) : null,
                fields.optTarget("then"),
                fields.optTarget("on_invalid"));
        if (node.onInvalid() != null && node.validation() == null) {
            fields.at("on_invalid").warn("\"on_invalid\" has no effect without \"validate\"");
        }
        fields.finish();
        return node;
    }

    private Node giftNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "npc", "count", "on_loved", "on_liked", "on_neutral", "on_disliked",
                "on_hated", "on_refused", "on_empty", "on_limit", "then");
        int count = fields.optInt("count", 1);
        if (count < 1 || count > MAX_GIFT_COUNT) {
            throw fields.at("count").fail("Count must be within 1.." + MAX_GIFT_COUNT);
        }
        Map<GiftCategory, Target> on = new EnumMap<>(GiftCategory.class);
        for (GiftCategory category : GiftCategory.VALUED) {
            Target target = fields.optTarget("on_" + category.id());
            if (target != null) {
                on.put(category, target);
            }
        }
        Node.Gift node = new Node.Gift(id, fields.optId("npc"), count, on, fields.optTarget("on_refused"), fields.optTarget("on_empty"),
                fields.optTarget("on_limit"), fields.optTarget("then"));
        if (node.then() == null && on.size() < GiftCategory.VALUED.size()) {
            fields.ctx().info("Gift node has no \"then\"; outcomes without their own target end the conversation");
        }
        fields.finish();
        return node;
    }

    private Node jumpNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type", "goto");
        Node.Jump node = new Node.Jump(id, fields.requireTarget("goto"));
        fields.finish();
        return node;
    }

    private Node endNode(String id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "type");
        fields.finish();
        return new Node.Jump(id, Target.END);
    }

    private static Node.LineMode mode(ContentFields fields) throws ContentException {
        String name = fields.optString("mode");
        if (name == null) {
            return Node.LineMode.ALL;
        }
        Node.LineMode mode = MODES.get(name.toLowerCase(Locale.ROOT));
        if (mode == null) {
            String suggestion = Suggestions.closest(name, MODES.keySet());
            throw fields.at("mode").fail("Unknown mode '" + name + "'" + (suggestion == null ? "; expected one of " + MODES.keySet() : " (did you mean '" + suggestion + "'?)"));
        }
        return mode;
    }

    private static Map<String, Node.LineMode> modes() {
        Map<String, Node.LineMode> modes = new LinkedHashMap<>();
        modes.put("all", Node.LineMode.ALL);
        modes.put("cycle", Node.LineMode.CYCLE);
        modes.put("shuffle", Node.LineMode.SHUFFLE);
        modes.put("random", Node.LineMode.RANDOM);
        modes.put("once", Node.LineMode.ONCE_THEN_LAST);
        modes.put("once_then_last", Node.LineMode.ONCE_THEN_LAST);
        return modes;
    }
}
