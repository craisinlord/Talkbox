package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import java.util.Objects;

public record KnowsMagicCondition(MagicSystem system, TbId id) implements Condition {
    public KnowsMagicCondition {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(id, "id");
    }

    public static KnowsMagicCondition parseGlyph(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "glyph");
        TbId glyph = MagicSystem.glyph(fields.requireString("glyph"), fields.at("glyph"));
        MagicSystem.ARS.noteInactive(ctx);
        fields.finish();
        return new KnowsMagicCondition(MagicSystem.ARS, glyph);
    }

    public static KnowsMagicCondition parseSpell(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "spell");
        TbId spell = MagicSystem.spell(fields.requireString("spell"), fields.at("spell"));
        MagicSystem.IRONS.noteInactive(ctx);
        fields.finish();
        return new KnowsMagicCondition(MagicSystem.IRONS, spell);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return AbilityQueries.GLOBAL.knows(system, ctx.playerId(), id);
    }

    @Override
    public String describe() {
        return "Requires knowing " + (system == MagicSystem.ARS ? "the glyph " : "the spell ") + id;
    }
}
