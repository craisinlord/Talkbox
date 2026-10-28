package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveJson;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class RewardParser {
    private RewardParser() {}

    static List<RewardGroup> parseGroups(JsonArray array, ParseContext ctx) throws ContentException {
        List<RewardGroup> groups = new ArrayList<>();
        if (array == null) {
            return groups;
        }
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            RewardGroup group = parseGroup(JsonFields.object(array.get(i), at), at);
            if (!keys.add(group.key())) {
                throw at.at("key").fail("Duplicate reward group '" + group.key() + "'");
            }
            groups.add(group);
        }
        return groups;
    }

    private static RewardGroup parseGroup(JsonObject json, ParseContext ctx) throws ContentException {
        String key = QuestParser.key(json, "key", ctx);
        JsonArray optionArray = JsonFields.optArray(json, "options", ctx);
        if (optionArray == null || optionArray.isEmpty()) {
            throw ctx.fail("A choose_one group needs at least one option");
        }
        List<RewardOption> options = new ArrayList<>();
        Set<String> optionKeys = new HashSet<>();
        ParseContext list = ctx.at("options");
        for (int i = 0; i < optionArray.size(); i++) {
            ParseContext at = list.at(i);
            JsonObject option = JsonFields.object(optionArray.get(i), at);
            String optionKey = QuestParser.key(option, "key", at);
            if (!optionKeys.add(optionKey)) {
                throw at.at("key").fail("Duplicate reward option '" + optionKey + "'");
            }
            options.add(new RewardOption(
                    optionKey,
                    ObjectiveJson.optText(option, "label", null, at),
                    JsonFields.optId(option, "icon", QuestObjectives.MINECRAFT, at),
                    LogicParsing.parseActions(option.get("actions"), at.at("actions"))));
        }
        return new RewardGroup(key, ObjectiveJson.optText(json, "title", null, ctx), options);
    }
}
