package com.craisinlord.talkbox.core.battle.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.google.gson.JsonObject;
import java.util.Map;

public final class BattleCategoryLoader implements CategoryLoader<BattleDefinition> {
    public static final String CATEGORY = ContentCategories.BATTLE;
    public static final BattleCategoryLoader INSTANCE = new BattleCategoryLoader();

    private BattleCategoryLoader() {}

    public static Map<TbId, BattleDefinition> all(ContentSet content) {
        return content.all(INSTANCE);
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public Class<BattleDefinition> type() {
        return BattleDefinition.class;
    }

    @Override
    public BattleDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A battle needs a file id");
        }
        return new BattleParser(logic).parse(id, json, ctx);
    }

    @Override
    public void validate(BattleDefinition battle, ContentSet content, ParseContext ctx) {
        BattleLint.check(battle, content, ctx);
    }
}
