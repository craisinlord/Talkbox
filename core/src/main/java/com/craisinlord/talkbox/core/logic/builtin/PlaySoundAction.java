package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record PlaySoundAction(TbId sound, float volume, float pitch) implements Action {
    public PlaySoundAction {
        Objects.requireNonNull(sound, "sound");
        if (volume < 0 || pitch <= 0) {
            throw new IllegalArgumentException("volume must be >= 0 and pitch > 0");
        }
    }

    public static PlaySoundAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        TbId sound = JsonFields.requireId(obj, "sound", ContextRefs.MINECRAFT, ctx);
        double volume = JsonFields.optDouble(obj, "volume", 1, ctx);
        if (volume < 0) {
            throw ctx.at("volume").fail("Expected a volume >= 0 but found " + obj.get("volume"));
        }
        double pitch = JsonFields.optDouble(obj, "pitch", 1, ctx);
        if (pitch <= 0) {
            throw ctx.at("pitch").fail("Expected a pitch > 0 but found " + obj.get("pitch"));
        }
        return new PlaySoundAction(sound, (float) volume, (float) pitch);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().playSound(sound, volume, pitch);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Play sound " + sound;
    }
}
