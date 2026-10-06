package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.TextSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

final class ChoiceParser {
    private static final String[] FIELDS = {
        "id", TextParsing.TEXT, TextParsing.TRANSLATE, TextParsing.FALLBACK, TextParsing.VALUES, "if", "show_locked", "locked_hint", "goto", "actions", "dim_when_taken", "once"
    };

    private final LogicReader logic;

    ChoiceParser(LogicReader logic) {
        this.logic = logic;
    }

    List<Choice> parseAll(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonArray()) {
            throw ctx.fail("\"choices\" must be a list");
        }
        JsonArray array = json.getAsJsonArray();
        List<Choice> choices = new ArrayList<>(array.size());
        List<String> keys = StableKeys.assign(array, StableKeys::text);
        for (int i = 0; i < array.size(); i++) {
            choices.add(parse(array.get(i), keys.get(i), ctx.at(i)));
        }
        return choices;
    }

    Choice parse(JsonElement json, String unnamedKey, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        String key = Keys.keyOr(fields, StableKeys.FIELD, unnamedKey);
        TextSource text = TextParsing.inline(fields);
        boolean showLocked = fields.optBool("show_locked", false);
        TextSource lockedHint = fields.optText("locked_hint");
        if (lockedHint != null && !showLocked) {
            fields.at("locked_hint").warn("\"locked_hint\" is only shown when \"show_locked\" is true");
        }
        if (showLocked && !fields.has("if")) {
            fields.at("show_locked").warn("\"show_locked\" has no effect on a choice without \"if\"");
        }
        Choice choice = new Choice(
                key,
                text,
                fields.condition("if", logic),
                showLocked,
                lockedHint,
                fields.requireTarget("goto"),
                fields.actions("actions", logic),
                fields.optBool("dim_when_taken", true),
                fields.optBool("once", false));
        fields.finish();
        return choice;
    }
}
