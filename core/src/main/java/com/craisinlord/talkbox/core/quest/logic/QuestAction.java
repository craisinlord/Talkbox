package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.quest.QuestControl;
import com.google.gson.JsonElement;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiPredicate;

public record QuestAction(TbId quest, Operation operation) implements Action {
    public enum Operation {
        START(QuestControl::start),
        ADVANCE(QuestControl::advanceStage),
        COMPLETE(QuestControl::complete),
        FAIL(QuestControl::fail),
        RESET(QuestControl::reset),
        ABANDON(QuestControl::abandon);

        private final BiPredicate<QuestControl, TbId> apply;

        Operation(BiPredicate<QuestControl, TbId> apply) {
            this.apply = apply;
        }

        public boolean apply(QuestControl control, TbId quest) {
            return apply.test(control, quest);
        }
    }

    public QuestAction {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(operation, "operation");
    }

    public static ActionFactory factory(Operation operation) {
        return (element, ctx) -> new QuestAction(questId(element, ctx), operation);
    }

    static TbId questId(JsonElement element, ParseContext ctx) throws ContentException {
        return JsonFields.requireId(JsonFields.object(element, ctx), "quest", ctx.defaultNamespace(), ctx);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        operation.apply(ctx.questControl(), quest);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return operation.name().toLowerCase(Locale.ROOT) + " quest " + quest;
    }
}
