package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;

public final class QuestLogic {
    public static final TbId QUEST = TbId.talkbox("quest");
    public static final TbId QUEST_AVAILABLE = TbId.talkbox("quest_available");
    public static final TbId START_QUEST = TbId.talkbox("start_quest");
    public static final TbId ADVANCE_QUEST = TbId.talkbox("advance_quest");
    public static final TbId SET_QUEST_STAGE = TbId.talkbox("set_quest_stage");
    public static final TbId QUEST_PROGRESS = TbId.talkbox("quest_progress");
    public static final TbId COMPLETE_QUEST = TbId.talkbox("complete_quest");
    public static final TbId TURN_IN_QUEST = TbId.talkbox("turn_in_quest");
    public static final TbId FAIL_QUEST = TbId.talkbox("fail_quest");
    public static final TbId RESET_QUEST = TbId.talkbox("reset_quest");
    public static final TbId ABANDON_QUEST = TbId.talkbox("abandon_quest");
    public static final TbId CHOOSE_QUEST_REWARD = TbId.talkbox("choose_quest_reward");

    private QuestLogic() {}

    public static synchronized void registerAll() {
        QuestObjectives.registerBuiltins();
        condition(QUEST, QuestStateCondition::parse);
        condition(QUEST_AVAILABLE, QuestAvailableCondition::parse);
        action(START_QUEST, QuestAction.factory(QuestAction.Operation.START));
        action(ADVANCE_QUEST, QuestAction.factory(QuestAction.Operation.ADVANCE));
        action(SET_QUEST_STAGE, SetQuestStageAction::parse);
        action(QUEST_PROGRESS, QuestProgressAction::parse);
        action(COMPLETE_QUEST, QuestAction.factory(QuestAction.Operation.COMPLETE));
        action(TURN_IN_QUEST, TurnInQuestAction::parse);
        action(FAIL_QUEST, QuestAction.factory(QuestAction.Operation.FAIL));
        action(RESET_QUEST, QuestAction.factory(QuestAction.Operation.RESET));
        action(ABANDON_QUEST, QuestAction.factory(QuestAction.Operation.ABANDON));
        action(CHOOSE_QUEST_REWARD, ChooseRewardAction::parse);
    }

    private static void condition(TbId id, ConditionFactory factory) {
        register(TalkboxRegistries.CONDITIONS, id, factory);
    }

    private static void action(TbId id, ActionFactory factory) {
        register(TalkboxRegistries.ACTIONS, id, factory);
    }

    private static <T> void register(Registry<T> registry, TbId id, T value) {
        if (!registry.contains(id)) {
            registry.register(id, value);
        }
    }
}
