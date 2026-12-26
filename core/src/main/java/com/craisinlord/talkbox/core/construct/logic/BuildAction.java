package com.craisinlord.talkbox.core.construct.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.construct.BuildRequest;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

public record BuildAction(BuildRequest request) implements Action {
    private static final List<String> FIELDS = List.of("type", "id", "structure", "replaces", "piece", "at", "rotation", "dimension", "village", "speed",
            "effects", "entities", "flag", "needs", "stages", "workers", "residents", "find", "ignore_claims");

    public static BuildAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, FIELDS);
        String namespace = ctx.defaultNamespace();
        TbId structure = JsonFields.requireId(obj, "structure", namespace, ctx);
        TbId replaces = JsonFields.optId(obj, "replaces", namespace, ctx);
        double speed = JsonFields.optDouble(obj, "speed", BuildRequest.DEFAULT_SPEED, ctx);
        if (!(speed > 0) || speed > BuildRequest.MAX_SPEED) {
            throw ctx.at("speed").fail("The speed must be above 0 and at most " + (int) BuildRequest.MAX_SPEED + " blocks a second");
        }
        return new BuildAction(new BuildRequest(JsonFields.optId(obj, "id", namespace, ctx), structure, replaces, BuildJson.site(obj, ctx),
                JsonFields.optId(obj, "village", namespace, ctx), speed, JsonFields.optBool(obj, "effects", true, ctx),
                JsonFields.optBool(obj, "entities", replaces == null, ctx), BuildJson.flag(obj, ctx), BuildJson.steps(obj, ctx),
                BuildJson.crew(obj, namespace, ctx), BuildJson.residents(obj, namespace, ctx), JsonFields.optBool(obj, "ignore_claims", false, ctx)));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.builds().start(request);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Build " + request.structure() + " at " + request.site();
    }
}
