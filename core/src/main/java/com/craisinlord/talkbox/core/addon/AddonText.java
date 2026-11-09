package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.text.TagValues;
import com.craisinlord.talkbox.core.api.text.TextEffect;
import com.craisinlord.talkbox.core.api.text.TextEffectParser;
import com.craisinlord.talkbox.core.api.text.TextTag;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.markup.MarkupTags;
import com.craisinlord.talkbox.core.markup.TagSpec;
import com.craisinlord.talkbox.core.markup.ValueRule;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.Map;
import java.util.Optional;

public final class AddonText {
    private AddonText() {}

    static void registerTag(TbId id, TextTag tag) {
        TagSpec spec = TagSpec.point(id.toString()).value(ValueRule.OPTIONAL).anyAttributes().substitution().build();
        AddonTypes.TEXT_TAGS.register(id, tag);
        MarkupTags.register(spec);
    }

    static void registerEffect(TbId id, TextEffectParser parser) {
        TagSpec spec = TagSpec.range(id.toString()).value(ValueRule.OPTIONAL).anyAttributes()
                .validator((value, attributes) -> problem(id, parser, value, attributes)).build();
        AddonTypes.TEXT_EFFECTS.register(id, parser);
        MarkupTags.register(spec);
    }

    public static Optional<TextEffect> effect(String tag, String value, Map<String, String> attributes) {
        TbId id = tag.indexOf(':') < 0 ? null : TbId.tryParse(tag, TbId.DEFAULT_NAMESPACE);
        Optional<TextEffectParser> parser = id == null ? Optional.empty() : AddonTypes.TEXT_EFFECTS.get(id);
        if (parser.isEmpty() || AddonErrors.isReported(AddonErrors.TEXT_EFFECT, id)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(parser.get().create(values(value, attributes)));
        } catch (RuntimeException | LinkageError e) {
            return Optional.empty();
        }
    }

    public static String replace(StyledText.Event event, EvalContext context) {
        TbId id = event.tag().indexOf(':') < 0 ? null : TbId.tryParse(event.tag(), TbId.DEFAULT_NAMESPACE);
        Optional<TextTag> tag = id == null ? Optional.empty() : AddonTypes.TEXT_TAGS.get(id);
        if (tag.isEmpty()) {
            return null;
        }
        try {
            String text = tag.get().replace(values(event.value(), event.attributes()), new AddonContext(context));
            return text == null ? "" : text;
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.TEXT_TAG, id, e);
            return "";
        }
    }

    private static Optional<String> problem(TbId id, TextEffectParser parser, String value, Map<String, String> attributes) {
        try {
            return parser.create(values(value, attributes)) == null ? Optional.of("[" + id + "] has no effect") : Optional.empty();
        } catch (RuntimeException | LinkageError e) {
            return Optional.of("[" + id + "]: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    private static TagValues values(String value, Map<String, String> attributes) {
        return new TagValues(Optional.ofNullable(value), attributes);
    }
}
