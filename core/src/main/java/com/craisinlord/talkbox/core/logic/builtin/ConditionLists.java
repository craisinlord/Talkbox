package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.stream.Collectors;

final class ConditionLists {
    private ConditionLists() {}

    static List<Condition> parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (json != null && json.isJsonArray()) {
            return LogicParsing.parseConditions(json.getAsJsonArray(), ctx);
        }
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        if (!JsonFields.has(obj, "conditions")) {
            throw ctx.fail("Expected an array of conditions or an object with a \"conditions\" array");
        }
        JsonElement list = obj.get("conditions");
        if (!list.isJsonArray()) {
            throw ctx.at("conditions").fail("Expected an array of conditions but found " + list);
        }
        return LogicParsing.parseConditions(list.getAsJsonArray(), ctx.at("conditions"));
    }

    static String describe(List<Condition> children, String joiner) {
        return children.stream().map(ConditionLists::describeChild).collect(Collectors.joining(joiner));
    }

    static String describeChild(Condition child) {
        boolean group = child instanceof AllCondition all && all.children().size() > 1
                || child instanceof AnyCondition any && any.children().size() > 1;
        return group ? "(" + child.describe() + ")" : child.describe();
    }
}
