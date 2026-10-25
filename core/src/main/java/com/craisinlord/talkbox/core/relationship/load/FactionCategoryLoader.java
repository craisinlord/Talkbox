package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.relationship.FactionDefinition;
import com.google.gson.JsonObject;
import java.util.Map;

public final class FactionCategoryLoader implements CategoryLoader<FactionDefinition> {
    public static final String CATEGORY = ContentCategories.FACTION;
    public static final FactionCategoryLoader INSTANCE = new FactionCategoryLoader();

    private FactionCategoryLoader() {}

    public static Map<TbId, FactionDefinition> all(ContentSet content) {
        return content.all(INSTANCE);
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public Class<FactionDefinition> type() {
        return FactionDefinition.class;
    }

    @Override
    public FactionDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A faction needs a file id");
        }
        return FactionParser.parse(id, json, ctx);
    }

    @Override
    public void validate(FactionDefinition faction, ContentSet content, ParseContext ctx) {
        RelationshipLint.checkFaction(faction, content, ctx);
    }
}
