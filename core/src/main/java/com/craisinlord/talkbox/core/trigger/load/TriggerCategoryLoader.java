package com.craisinlord.talkbox.core.trigger.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.google.gson.JsonObject;
import java.util.Map;

public final class TriggerCategoryLoader implements CategoryLoader<TriggerSet> {
    public static final String CATEGORY = ContentCategories.TRIGGER;
    public static final TriggerCategoryLoader INSTANCE = new TriggerCategoryLoader();

    private TriggerCategoryLoader() {}

    public static Map<TbId, TriggerSet> all(ContentSet content) {
        return content.all(INSTANCE);
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public Class<TriggerSet> type() {
        return TriggerSet.class;
    }

    @Override
    public TriggerSet parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A trigger set needs a file id");
        }
        return new TriggerParser(logic).parse(id, json, ctx);
    }

    @Override
    public void validate(TriggerSet set, ContentSet content, ParseContext ctx) {
        TriggerLint.check(set, content, ctx);
    }
}
