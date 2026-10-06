package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.load.parse.DialogueParser;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.google.gson.JsonObject;

public final class DialogueLoader implements CategoryLoader<DialogueDefinition> {
    public static final DialogueLoader INSTANCE = new DialogueLoader();

    private DialogueLoader() {}

    @Override
    public String category() {
        return ContentCategories.DIALOGUE;
    }

    @Override
    public Class<DialogueDefinition> type() {
        return DialogueDefinition.class;
    }

    @Override
    public DialogueDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        return new DialogueParser(logic).parse(json, ctx);
    }
}
