package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;

public final class QuestGuard {
    private static final String KIND = "quest";

    private QuestGuard() {}

    public static boolean passes(TbId quest, Condition condition, EvalContext ctx) {
        try {
            return condition.test(ctx);
        } catch (RuntimeException e) {
            report(quest, e);
            return false;
        }
    }

    static void report(TbId quest, RuntimeException error) {
        AddonErrors.errorOnce(KIND, quest, "Talkbox quest " + quest + " could not be evaluated", error);
    }
}
