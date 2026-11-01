package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

public final class ScriptLogic {
    private static final Gson GSON = new Gson();
    private static final TypeToken<Map<String, Object>> ARGS = new TypeToken<>() {};

    private ScriptLogic() {}

    @FunctionalInterface
    public interface ScriptCondition {
        boolean test(ServerPlayer player, String npc, Map<String, Object> args);
    }

    @FunctionalInterface
    public interface ScriptAction {
        void run(ServerPlayer player, String npc, Map<String, Object> args);
    }

    public static ConditionFactory conditionFactory(TbId id, ScriptCondition script) {
        Objects.requireNonNull(script, "script");
        return (json, ctx) -> new JsCondition(id, script, args(json, ctx));
    }

    public static ActionFactory actionFactory(TbId id, ScriptAction script) {
        Objects.requireNonNull(script, "script");
        return (json, ctx) -> new JsAction(id, script, args(json, ctx));
    }

    private static Map<String, Object> args(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        Map<String, Object> parsed = GSON.fromJson(obj, ARGS.getType());
        return parsed == null ? Map.of() : Collections.unmodifiableMap(parsed);
    }

    private static String npc(EvalContext ctx) {
        return ctx.npcId().map(TbId::toString).orElse("");
    }

    record JsCondition(TbId id, ScriptCondition script, Map<String, Object> args) implements Condition {
        @Override
        public boolean test(EvalContext ctx) {
            try {
                return script.test(ScriptPlayers.online(ctx.playerId()), npc(ctx), args);
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.errorOnce("KubeJS condition", id, "KubeJS condition " + id + " failed; it counts as not passed. Logged once until content is reloaded", e);
                return false;
            }
        }

        @Override
        public String describe() {
            return "KubeJS condition " + id;
        }
    }

    record JsAction(TbId id, ScriptAction script, Map<String, Object> args) implements Action {
        @Override
        public ActionResult execute(ActionContext ctx) {
            try {
                script.run(ScriptPlayers.online(ctx.playerId()), npc(ctx), args);
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.errorOnce("KubeJS action", id, "KubeJS action " + id + " failed. Logged once until content is reloaded", e);
            }
            return ActionResult.done();
        }

        @Override
        public String describe() {
            return "KubeJS action " + id;
        }
    }
}
