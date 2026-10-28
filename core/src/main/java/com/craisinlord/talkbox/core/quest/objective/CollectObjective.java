package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public record CollectObjective(IdMatcher item, boolean consume) implements ObjectiveLogic {
    public CollectObjective {
        Objects.requireNonNull(item, "item");
    }

    public static CollectObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new CollectObjective(
                ObjectiveJson.matcher(json, "item", QuestObjectives.MINECRAFT, ctx),
                JsonFields.optBool(json, "consume", false, ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.InventoryChanged || event instanceof QuestEvent.Poll) {
            return held(ctx);
        }
        return progress;
    }

    @Override
    public boolean readyForTurnIn(int required, EvalContext ctx) {
        return held(ctx) >= required;
    }

    @Override
    public Optional<ItemTake> takenAtTurnIn(int required) {
        return consume ? Optional.of(new ItemTake(item.toItemMatcher(), required)) : Optional.empty();
    }

    @Override
    public String describe() {
        return "collect " + item;
    }

    private int held(EvalContext ctx) {
        return ctx.world().countItems(item.toItemMatcher());
    }
}
