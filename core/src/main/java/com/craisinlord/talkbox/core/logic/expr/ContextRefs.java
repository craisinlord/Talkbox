package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.Optional;

public final class ContextRefs {
    public static final String MINECRAFT = "minecraft";
    public static final long TICKS_PER_DAY = 24000L;

    private ContextRefs() {}

    public static Optional<TbId> npc(EvalContext ctx, TbId explicit) {
        return explicit != null ? Optional.of(explicit) : ctx.npcId();
    }

    public static Optional<TbId> dialogue(EvalContext ctx, TbId explicit) {
        return explicit != null ? Optional.of(explicit) : ctx.dialogueId();
    }

    public static String choice(EvalContext ctx, String ref) {
        String full = ref.indexOf('#') >= 0 ? ref : ctx.dialogueId().map(dialogue -> dialogue + "#" + ref).orElse(ref);
        return ctx.memory().choiceRef(full);
    }

    public static int timeOfDay(EvalContext ctx) {
        return (int) Math.floorMod(ctx.world().dayTime(), TICKS_PER_DAY);
    }
}
