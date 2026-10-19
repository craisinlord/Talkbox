package com.craisinlord.talkbox.core.bark.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bootstrap.MarkupTextValidator;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.lint.TextValidator;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Objects;

public final class BarkCategoryLoader implements CategoryLoader<BarkSet> {
    public static final String CATEGORY = ContentCategories.BARK;
    public static final BarkCategoryLoader INSTANCE = new BarkCategoryLoader(MarkupTextValidator.STRICT);

    private final TextValidator textValidator;

    public BarkCategoryLoader(TextValidator textValidator) {
        this.textValidator = Objects.requireNonNull(textValidator, "textValidator");
    }

    public static Map<TbId, BarkSet> all(ContentSet content) {
        return content.all(INSTANCE);
    }

    @Override
    public String category() {
        return CATEGORY;
    }

    @Override
    public Class<BarkSet> type() {
        return BarkSet.class;
    }

    @Override
    public BarkSet parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A bark set needs a file id");
        }
        return new BarkSetParser(logic).parse(id, json, ctx);
    }

    @Override
    public void validate(BarkSet set, ContentSet content, ParseContext ctx) {
        new BarkLint(textValidator).check(set, content, ctx);
    }
}
