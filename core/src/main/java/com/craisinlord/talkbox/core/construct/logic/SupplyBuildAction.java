package com.craisinlord.talkbox.core.construct.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

public record SupplyBuildAction(TbId id, TbId village) implements Action {
    private static final VariableRef TAKEN = new VariableRef(VariableScope.SESSION, "build_taken");
    private static final VariableRef MISSING = new VariableRef(VariableScope.SESSION, "build_missing");

    public static SupplyBuildAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "id", "village"));
        return new SupplyBuildAction(JsonFields.requireId(obj, "id", ctx.defaultNamespace(), ctx),
                JsonFields.optId(obj, "village", ctx.defaultNamespace(), ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.variables().set(TAKEN, Value.of(ctx.builds().supply(id, village, ctx.effects())));
        ctx.variables().set(MISSING, Value.of(ctx.buildView().status(id, village).missingItems()));
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Take what the build " + id + " needs";
    }
}
