package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Action;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record DirectiveHook(Target start, List<Action> actions, JsonObject raw, String namespace) {
    public static final DirectiveHook NONE = new DirectiveHook(null, List.of(), new JsonObject(), TbId.DEFAULT_NAMESPACE);

    public DirectiveHook {
        actions = actions == null ? List.of() : List.copyOf(actions);
        raw = raw == null ? new JsonObject() : raw.deepCopy();
        namespace = namespace == null ? TbId.DEFAULT_NAMESPACE : namespace;
    }

    public boolean isEmpty() {
        return start == null && actions.isEmpty();
    }

    public static DirectiveHook parse(JsonElement json, ParseContext ctx, LogicReader logic) throws ContentException {
        Objects.requireNonNull(logic, "logic");
        if (json == null || json.isJsonNull()) {
            return NONE;
        }
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("start", "actions"));
        Target start = null;
        if (JsonFields.has(obj, "start")) {
            start = ContentFields.parseTarget(JsonFields.requireToken(obj, "start", ctx), ctx.at("start"));
            if (!(start instanceof Target.Dialogue) && !(start instanceof Target.Sequence)) {
                throw ctx.at("start").fail("\"start\" must be @dialogue:<id>[#node] or @sequence:<id>");
            }
        }
        List<Action> actions = JsonFields.has(obj, "actions") ? logic.actions(obj.get("actions"), ctx.at("actions")) : List.of();
        return new DirectiveHook(start, actions, obj, ctx.defaultNamespace());
    }
}
