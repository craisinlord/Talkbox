package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.Optional;

public interface ObjectiveLogic {
    int update(QuestEvent event, int progress, int required, EvalContext ctx);

    default boolean readyForTurnIn(int required, EvalContext ctx) {
        return true;
    }

    default void onTurnIn(int required, ActionContext ctx) {}

    default Optional<ItemTake> takenAtTurnIn(int required) {
        return Optional.empty();
    }

    default String describe() {
        return getClass().getSimpleName();
    }
}
