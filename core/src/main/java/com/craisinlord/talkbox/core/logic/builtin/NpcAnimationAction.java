package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Objects;

public record NpcAnimationAction(Kind kind, String name, int ticks) implements Action {
    private static final String DURATION = "duration";

    public enum Kind {
        GESTURE,
        EMOTE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public NpcAnimationAction {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
    }

    public NpcAnimationAction(Kind kind, String name) {
        this(kind, name, GestureCatalog.DEFAULT_TICKS);
    }

    public static NpcAnimationAction parseGesture(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String name = JsonFields.requireToken(obj, Kind.GESTURE.key(), ctx);
        GestureCatalog.problem(name).ifPresent(ctx.at(Kind.GESTURE.key())::warn);
        double seconds = JsonFields.optDouble(obj, DURATION, 0, ctx);
        return new NpcAnimationAction(Kind.GESTURE, name, GestureCatalog.ticks(seconds));
    }

    public static NpcAnimationAction parseEmote(JsonElement json, ParseContext ctx) throws ContentException {
        return parse(Kind.EMOTE, json, ctx);
    }

    private static NpcAnimationAction parse(Kind kind, JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new NpcAnimationAction(kind, JsonFields.requireToken(obj, kind.key(), ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        if (kind == Kind.GESTURE) {
            ctx.effects().npcGesture(name, ticks);
        } else {
            ctx.effects().npcEmote(name);
        }
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return (kind == Kind.GESTURE ? "Gesture " : "Emote ") + name;
    }
}
