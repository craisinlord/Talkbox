package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import com.craisinlord.talkbox.core.sequence.timeline.TimelineCompiler;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SequenceCategoryLoader implements CategoryLoader<SequenceDefinition> {
    public static final SequenceCategoryLoader INSTANCE = new SequenceCategoryLoader();

    private SequenceCategoryLoader() {}

    @Override
    public String category() {
        return ContentCategories.SEQUENCE;
    }

    @Override
    public Class<SequenceDefinition> type() {
        return SequenceDefinition.class;
    }

    @Override
    public SequenceDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A sequence needs a file id");
        }
        return new SequenceParser(logic).parse(id, json, ctx);
    }

    @Override
    public void validate(SequenceDefinition sequence, ContentSet content, ParseContext ctx) {
        SequenceLint.check(sequence, TimelineCompiler.compile(sequence), content, ctx);
    }

    public static Map<TbId, Timeline> compileAll(ContentSet content) {
        Map<TbId, Timeline> result = new LinkedHashMap<>();
        for (SequenceDefinition definition : content.all(INSTANCE).values()) {
            result.put(definition.id(), TimelineCompiler.compile(definition));
        }
        return result;
    }
}
