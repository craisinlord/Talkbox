package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.logic.ActionOutcome;
import com.craisinlord.talkbox.core.api.logic.TalkboxAction;
import com.craisinlord.talkbox.core.api.logic.TalkboxActionContext;
import com.craisinlord.talkbox.core.api.logic.TalkboxCondition;
import com.craisinlord.talkbox.core.api.logic.TalkboxContext;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.google.gson.JsonElement;
import java.util.List;
import java.util.stream.Collectors;

public final class NestedLogic {
    private static final String FOREIGN = "This context was not made by Talkbox";

    private NestedLogic() {}

    public static TalkboxCondition condition(JsonElement json, ParseContext context) throws ContentException {
        Condition condition = LogicParsing.parseCondition(json, context);
        return new TalkboxCondition() {
            @Override
            public boolean test(TalkboxContext given) {
                if (given instanceof AddonContext known) {
                    return condition.test(known.unwrap());
                }
                throw new IllegalArgumentException(FOREIGN);
            }

            @Override
            public String describe() {
                return condition.describe();
            }
        };
    }

    public static TalkboxAction actions(JsonElement json, ParseContext context) throws ContentException {
        List<Action> actions = List.copyOf(LogicParsing.parseActions(json, context));
        return new TalkboxAction() {
            @Override
            public ActionOutcome run(TalkboxActionContext given) {
                if (given instanceof AddonContext.Acting known) {
                    return ActionRunner.runToEnd(actions, known.unwrap()) ? ActionOutcome.endConversation() : ActionOutcome.done();
                }
                throw new IllegalArgumentException(FOREIGN);
            }

            @Override
            public String describe() {
                return actions.stream().map(Action::describe).collect(Collectors.joining(", "));
            }
        };
    }
}
