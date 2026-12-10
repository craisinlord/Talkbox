package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record BattleCondition(Kind kind, TbId battle, int atLeast) implements Condition {
    public enum Kind {
        ACTIVE, STARTED, WON, LOST;

        String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public BattleCondition {
        Objects.requireNonNull(kind, "kind");
        atLeast = Math.max(1, atLeast);
    }

    public static BattleCondition parse(Kind kind, JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "battle", "at_least"));
        TbId battle = JsonFields.optId(obj, "battle", ctx.defaultNamespace(), ctx);
        if (battle == null && kind != Kind.ACTIVE) {
            throw ctx.at("battle").fail("\"battle\" is required");
        }
        return new BattleCondition(kind, battle, JsonFields.optInt(obj, "at_least", 1, 1, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        BattleAccess battles = ctx.battles();
        switch (kind) {
            case ACTIVE:
                return battles.active(battle);
            case STARTED:
                return battles.started(battle) >= atLeast;
            case WON:
                return battles.won(battle) >= atLeast;
            default:
                return battles.lost(battle) >= atLeast;
        }
    }

    @Override
    public String describe() {
        return (battle == null ? "any battle" : "battle " + battle) + " " + kind.label();
    }
}
