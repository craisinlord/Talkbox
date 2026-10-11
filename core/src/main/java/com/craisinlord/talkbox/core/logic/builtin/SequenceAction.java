package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.stream.Collectors;

public record SequenceAction(List<Action> steps) implements CompositeAction {
    public SequenceAction {
        steps = List.copyOf(steps);
    }

    public static SequenceAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (json != null && json.isJsonArray()) {
            return new SequenceAction(LogicParsing.parseActions(json, ctx));
        }
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        if (!JsonFields.has(obj, "actions")) {
            throw ctx.fail("Missing required field \"actions\"");
        }
        JsonElement actions = obj.get("actions");
        if (!actions.isJsonArray()) {
            throw ctx.at("actions").fail("Expected an array of actions but found " + actions);
        }
        return new SequenceAction(LogicParsing.parseActions(actions, ctx.at("actions")));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        return ActionRunner.runToEnd(steps, ctx) ? new ActionResult.EndConversation() : ActionResult.done();
    }

    @Override
    public String describe() {
        return "Sequence [" + steps.stream().map(Action::describe).collect(Collectors.joining(", ")) + "]";
    }
}
