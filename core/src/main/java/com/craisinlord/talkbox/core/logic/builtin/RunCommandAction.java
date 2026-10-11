package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record RunCommandAction(CommandTemplate command, boolean asPlayer) implements Action {
    public RunCommandAction {
        Objects.requireNonNull(command, "command");
    }

    public static RunCommandAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String command = JsonFields.requireToken(obj, "command", ctx);
        if (command.startsWith("/")) {
            command = command.substring(1).trim();
        }
        if (command.isEmpty()) {
            throw ctx.at("command").fail("Expected a command");
        }
        String as = JsonFields.optToken(obj, "as", "server", ctx);
        if (!as.equals("server") && !as.equals("player")) {
            throw ctx.at("as").fail("Unknown value '" + as + "'; expected server or player");
        }
        return new RunCommandAction(CommandTemplate.compile(command), as.equals("player"));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().runCommand(command.render(ctx), asPlayer);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Run /" + command.source() + (asPlayer ? " as player" : "");
    }
}
