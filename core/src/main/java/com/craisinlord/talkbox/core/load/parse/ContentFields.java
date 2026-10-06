package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.google.gson.JsonElement;
import java.util.List;
import java.util.Objects;

public final class ContentFields extends JsonFields {
    private ContentFields(JsonFields fields) {
        super(fields);
    }

    public static ContentFields of(JsonElement element, ParseContext ctx, String... known) throws ContentException {
        return new ContentFields(JsonFields.of(element, ctx, known));
    }

    public Target requireTarget(String key) throws ContentException {
        return parseTarget(requireString(key), at(key));
    }

    public Target optTarget(String key) throws ContentException {
        String value = optString(key);
        return value == null ? null : parseTarget(value, at(key));
    }

    public TextSource requireText(String key) throws ContentException {
        return TextParsing.text(require(key), at(key));
    }

    public TextSource optText(String key) throws ContentException {
        return has(key) ? TextParsing.text(json().get(key), at(key)) : null;
    }

    public Condition condition(String key, LogicReader logic) throws ContentException {
        return has(key) ? Objects.requireNonNull(logic.condition(json().get(key), at(key)), "condition") : Condition.ALWAYS;
    }

    public List<Action> actions(String key, LogicReader logic) throws ContentException {
        return has(key) ? List.copyOf(logic.actions(json().get(key), at(key))) : List.of();
    }

    public static Target parseTarget(String value, ParseContext ctx) throws ContentException {
        try {
            Target target = Target.parse(value, ctx.defaultNamespace());
            if (target instanceof Target.Node node) {
                Keys.requireValid(node.node(), "node name", ctx);
            }
            return target;
        } catch (IllegalArgumentException e) {
            throw ctx.fail("Invalid target '" + value + "': " + e.getMessage());
        }
    }
}
