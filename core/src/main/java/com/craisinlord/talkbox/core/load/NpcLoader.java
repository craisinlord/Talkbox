package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.load.parse.NpcParser;
import com.google.gson.JsonObject;

public final class NpcLoader implements CategoryLoader<NpcDefinition> {
    public static final NpcLoader INSTANCE = new NpcLoader();

    private NpcLoader() {}

    @Override
    public String category() {
        return ContentCategories.NPC;
    }

    @Override
    public Class<NpcDefinition> type() {
        return NpcDefinition.class;
    }

    @Override
    public NpcDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        return new NpcParser(logic).parse(json, ctx);
    }
}
