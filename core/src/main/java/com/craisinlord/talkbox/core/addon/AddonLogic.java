package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.logic.ActionOutcome;
import com.craisinlord.talkbox.core.api.logic.ActionParser;
import com.craisinlord.talkbox.core.api.logic.ConditionParser;
import com.craisinlord.talkbox.core.api.logic.ObjectiveEvent;
import com.craisinlord.talkbox.core.api.logic.ObjectiveParser;
import com.craisinlord.talkbox.core.api.logic.TalkboxAction;
import com.craisinlord.talkbox.core.api.logic.TalkboxCondition;
import com.craisinlord.talkbox.core.api.logic.TalkboxObjective;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveFactory;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveLogic;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

final class AddonLogic {
    private AddonLogic() {}

    static ConditionFactory condition(TbId id, ConditionParser parser) {
        return (json, ctx) -> new AddonCondition(id, parsed(id, parser.parse(JsonFields.objectOrEmpty(json, ctx), ctx), ctx));
    }

    static ActionFactory action(TbId id, ActionParser parser) {
        return (json, ctx) -> new AddonAction(id, parsed(id, parser.parse(JsonFields.objectOrEmpty(json, ctx), ctx), ctx));
    }

    static ObjectiveFactory objective(TbId id, ObjectiveParser parser) {
        return (json, ctx) -> new AddonObjective(id, parsed(id, parser.parse(json, ctx), ctx));
    }

    static <T> T parsed(TbId id, T result, ParseContext ctx) throws ContentException {
        if (result == null) {
            throw ctx.fail("The mod '" + id.namespace() + "' returned nothing for " + id);
        }
        return result;
    }

    private record AddonCondition(TbId id, TalkboxCondition logic) implements Condition {
        @Override
        public boolean test(EvalContext ctx) {
            try {
                return logic.test(new AddonContext(ctx));
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.CONDITION, id, e);
                throw new IllegalStateException(id + " failed: " + e, e);
            }
        }

        @Override
        public String describe() {
            return id + " " + logic.describe();
        }
    }

    private record AddonAction(TbId id, TalkboxAction logic) implements Action {
        @Override
        public ActionResult execute(ActionContext ctx) {
            ActionOutcome outcome;
            try {
                outcome = logic.run(new AddonContext.Acting(ctx));
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.ACTION, id, e);
                throw new IllegalStateException(id + " failed: " + e, e);
            }
            if (outcome instanceof ActionOutcome.Wait wait) {
                return ActionResult.waitTicks(wait.ticks());
            }
            return outcome instanceof ActionOutcome.EndConversation ? new ActionResult.EndConversation() : ActionResult.done();
        }

        @Override
        public String describe() {
            return id + " " + logic.describe();
        }
    }

    private record AddonObjective(TbId id, TalkboxObjective logic) implements ObjectiveLogic {
        @Override
        public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
            try {
                return logic.update(event(event), progress, required, new AddonContext(ctx));
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.OBJECTIVE, id, e);
                return progress;
            }
        }

        @Override
        public boolean readyForTurnIn(int required, EvalContext ctx) {
            try {
                return logic.readyForTurnIn(required, new AddonContext(ctx));
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.OBJECTIVE, id, e);
                return false;
            }
        }

        @Override
        public void onTurnIn(int required, ActionContext ctx) {
            try {
                logic.onTurnIn(required, new AddonContext.Acting(ctx));
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.OBJECTIVE, id, e);
            }
        }

        @Override
        public String describe() {
            return id + " " + logic.describe();
        }
    }

    static ObjectiveEvent event(QuestEvent event) {
        if (event instanceof QuestEvent.Kill kill) {
            return event(ObjectiveEvent.Kind.KILL, kill.entityType(), kill::tags, "", 1);
        }
        if (event instanceof QuestEvent.Craft craft) {
            return event(ObjectiveEvent.Kind.CRAFT, craft.item(), craft::tags, "", craft.count());
        }
        if (event instanceof QuestEvent.Talk talk) {
            return event(ObjectiveEvent.Kind.TALK, talk.npc(), Set::of, "", 1);
        }
        if (event instanceof QuestEvent.NodeReached node) {
            return event(ObjectiveEvent.Kind.NODE_REACHED, node.dialogue(), Set::of, node.node(), 1);
        }
        if (event instanceof QuestEvent.Move move) {
            return event(ObjectiveEvent.Kind.MOVED, move.dimension(), move::structures, move.biome() == null ? "" : move.biome().toString(), 1);
        }
        if (event instanceof QuestEvent.AdvancementEarned earned) {
            return event(ObjectiveEvent.Kind.ADVANCEMENT, earned.advancement(), Set::of, "", 1);
        }
        if (event instanceof QuestEvent.BlockInteract block) {
            return event(ObjectiveEvent.Kind.BLOCK_USED, block.block(), block::tags, block.boundNpc() == null ? "" : block.boundNpc().toString(), 1);
        }
        if (event instanceof QuestEvent.HandIn handIn) {
            return event(ObjectiveEvent.Kind.HANDED_IN, handIn.item(), handIn::tags, handIn.npc() == null ? "" : handIn.npc().toString(), handIn.count());
        }
        if (event instanceof QuestEvent.Custom custom) {
            return event(ObjectiveEvent.Kind.CUSTOM, custom.key(), Set::of, "", custom.amount());
        }
        ObjectiveEvent.Kind kind = event instanceof QuestEvent.InventoryChanged ? ObjectiveEvent.Kind.INVENTORY_CHANGED : ObjectiveEvent.Kind.POLL;
        return new AddonEvent(kind, Optional.empty(), Set::of, "", 0);
    }

    private static ObjectiveEvent event(ObjectiveEvent.Kind kind, TbId id, Supplier<Set<TbId>> tags, String detail, int amount) {
        return new AddonEvent(kind, Optional.of(id), tags, detail, amount);
    }
}
