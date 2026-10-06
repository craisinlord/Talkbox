package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Condition;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

final class LineParser {
    private static final String[] FIELDS = {
        "id", TextParsing.TEXT, TextParsing.TRANSLATE, TextParsing.FALLBACK, TextParsing.VALUES, "speaker", "if", "weight", "actions", "mood", "voice"
    };

    private final LogicReader logic;
    private final CueParser cues;

    LineParser(LogicReader logic, CueParser cues) {
        this.logic = logic;
        this.cues = cues;
    }

    List<Line> parseAll(JsonElement json, TbId nodeSpeaker, ParseContext ctx) throws ContentException {
        List<Line> lines = new ArrayList<>();
        List<String> keys = StableKeys.assign(json, StableKeys::text);
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                lines.add(parse(array.get(i), keys.get(i), nodeSpeaker, ctx.at(i)));
            }
        } else {
            lines.add(parse(json, keys.get(0), nodeSpeaker, ctx.at(0)));
        }
        return lines;
    }

    Line parse(JsonElement json, String unnamedKey, TbId nodeSpeaker, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            TextSource literal = TextSource.literal(json.getAsString());
            return new Line(unnamedKey, nodeSpeaker, literal, Condition.ALWAYS, 1, List.of(), null, null, cues.parse(literal, ctx));
        }
        if (!json.isJsonObject()) {
            throw ctx.fail("A line must be a string or an object with \"text\" or \"translate\"");
        }
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        String key = Keys.keyOr(fields, StableKeys.FIELD, unnamedKey);
        TextSource text = TextParsing.inline(fields);
        TbId speaker = fields.has("speaker") ? fields.requireId("speaker") : nodeSpeaker;
        Condition condition = fields.condition("if", logic);
        int weight = fields.optInt("weight", 1);
        if (weight < 0) {
            throw fields.at("weight").fail("Weight must be 0 or more");
        }
        Line line = new Line(key, speaker, text, condition, weight, fields.actions("actions", logic), fields.optString("mood"), fields.optId("voice"),
                cues.parse(text, ctx));
        fields.finish();
        return line;
    }
}
