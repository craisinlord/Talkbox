package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;

public final class BattleLogic {
    public static final TbId START_BATTLE = TbId.talkbox("start_battle");
    public static final TbId END_BATTLE = TbId.talkbox("end_battle");
    public static final TbId BATTLE_ACTIVE = TbId.talkbox("battle_active");
    public static final TbId BATTLE_STARTED = TbId.talkbox("battle_started");
    public static final TbId BATTLE_WON = TbId.talkbox("battle_won");
    public static final TbId BATTLE_LOST = TbId.talkbox("battle_lost");
    public static final TbId SET_SIDE = TbId.talkbox("set_side");
    public static final TbId NPC_SIDE = TbId.talkbox("npc_side");
    public static final TbId NPC_ESCAPED = TbId.talkbox("npc_escaped");

    private BattleLogic() {}

    public static synchronized void registerAll() {
        action(START_BATTLE, StartBattleAction::parse);
        action(END_BATTLE, EndBattleAction::parse);
        action(SET_SIDE, SetSideAction::parse);
        condition(NPC_SIDE, NpcSideCondition::parse);
        condition(NPC_ESCAPED, NpcEscapedCondition::parse);
        condition(BATTLE_ACTIVE, (json, ctx) -> BattleCondition.parse(BattleCondition.Kind.ACTIVE, json, ctx));
        condition(BATTLE_STARTED, (json, ctx) -> BattleCondition.parse(BattleCondition.Kind.STARTED, json, ctx));
        condition(BATTLE_WON, (json, ctx) -> BattleCondition.parse(BattleCondition.Kind.WON, json, ctx));
        condition(BATTLE_LOST, (json, ctx) -> BattleCondition.parse(BattleCondition.Kind.LOST, json, ctx));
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
