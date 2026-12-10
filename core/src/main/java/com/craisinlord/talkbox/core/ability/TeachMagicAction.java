package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import java.util.Objects;

public record TeachMagicAction(MagicSystem system, TbId id) implements Action {
    public TeachMagicAction {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(id, "id");
    }

    public static TeachMagicAction parseGlyph(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "glyph");
        TbId glyph = MagicSystem.glyph(fields.requireString("glyph"), fields.at("glyph"));
        MagicSystem.ARS.noteInactive(ctx);
        fields.finish();
        return new TeachMagicAction(MagicSystem.ARS, glyph);
    }

    public static TeachMagicAction parseSpell(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "spell");
        TbId spell = MagicSystem.spell(fields.requireString("spell"), fields.at("spell"));
        MagicSystem.IRONS.noteInactive(ctx);
        fields.finish();
        return new TeachMagicAction(MagicSystem.IRONS, spell);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        AbilityQueries.GLOBAL.teach(system, ctx.playerId(), id);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return (system == MagicSystem.ARS ? "Unlocks the glyph " : "Teaches the spell ") + id;
    }
}
