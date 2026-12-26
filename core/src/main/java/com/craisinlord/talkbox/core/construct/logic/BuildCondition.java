package com.craisinlord.talkbox.core.construct.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.construct.BuildStatus;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public record BuildCondition(TbId id, TbId village, BuildStatus.State state, String stage, String finished, Comparison percent) implements Condition {
    private static final List<String> FIELDS = List.of("type", "id", "village", "state", "stage", "stage_done", "equals", "not_equals", "min", "max",
            "greater_than", "less_than");

    public static BuildCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, FIELDS);
        String stage = JsonFields.optString(obj, "stage", null, ctx);
        String finished = JsonFields.optString(obj, "stage_done", null, ctx);
        Comparison percent = Comparison.isPresent(obj) ? Comparison.parse(obj, ctx) : null;
        BuildStatus.State state = stage == null && finished == null && percent == null ? BuildStatus.State.DONE : null;
        if (JsonFields.has(obj, "state")) {
            String name = JsonFields.requireString(obj, "state", ctx);
            state = BuildStatus.State.byName(name).orElseThrow(() -> ctx.at("state").fail("Unknown state '" + name + "'; expected "
                    + Arrays.stream(BuildStatus.State.values()).map(BuildStatus.State::serializedName).collect(Collectors.joining(", "))));
        }
        return new BuildCondition(JsonFields.requireId(obj, "id", ctx.defaultNamespace(), ctx),
                JsonFields.optId(obj, "village", ctx.defaultNamespace(), ctx), state, stage, finished, percent);
    }

    @Override
    public boolean test(EvalContext ctx) {
        BuildStatus status = ctx.buildView().status(id, village);
        return (state == null || state == status.state())
                && (stage == null || stage.equals(status.step()))
                && (finished == null || status.finished().contains(finished))
                && (percent == null || percent.test(status.percent()));
    }

    @Override
    public String describe() {
        return "Build " + id + (state == null ? "" : " is " + state.serializedName()) + (stage == null ? "" : " at stage " + stage)
                + (finished == null ? "" : " past stage " + finished) + (percent == null ? "" : " " + percent.describe() + "%");
    }
}
