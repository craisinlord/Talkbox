package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.relationship.RelationshipProfile;
import com.google.gson.JsonObject;
import java.util.Map;

public final class RelationshipCategoryLoader implements CategoryLoader<RelationshipProfile> {
    public static final String CATEGORY = ContentCategories.RELATIONSHIP;
    public static final RelationshipCategoryLoader INSTANCE = new RelationshipCategoryLoader();

    private RelationshipCategoryLoader() {}

    public static Map<TbId, RelationshipProfile> all(ContentSet content) {
        return content.all(INSTANCE);
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public Class<RelationshipProfile> type() {
        return RelationshipProfile.class;
    }

    @Override
    public RelationshipProfile parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A relationship profile needs a file id");
        }
        return ProfileParser.parse(id, json, ctx);
    }

    @Override
    public void validate(RelationshipProfile profile, ContentSet content, ParseContext ctx) {
        RelationshipLint.checkProfile(profile, content, ctx);
    }
}
