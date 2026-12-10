package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.ship.OnShipCondition;
import com.craisinlord.talkbox.core.ship.ShipMovingCondition;
import com.craisinlord.talkbox.core.ship.ShipNearCondition;

public final class BehaviorLogic {
    public static final TbId WALK_TO = TbId.talkbox("walk_to");
    public static final TbId FOLLOW = TbId.talkbox("follow");
    public static final TbId LEAD = TbId.talkbox("lead");
    public static final TbId ALLY = TbId.talkbox("ally");
    public static final TbId STOP_MOVING = TbId.talkbox("stop_moving");
    public static final TbId STOP_FOLLOWING = TbId.talkbox("stop_following");
    public static final TbId GO_HOME = TbId.talkbox("go_home");
    public static final TbId SET_HOME = TbId.talkbox("set_home");
    public static final TbId SET_IDLE = TbId.talkbox("set_idle");
    public static final TbId NPC_ACTIVITY = TbId.talkbox("npc_activity");
    public static final TbId NPC_ALIVE = TbId.talkbox("npc_alive");
    public static final TbId SCHEDULE = TbId.talkbox("schedule");
    public static final TbId VOYAGE = TbId.talkbox("voyage");
    public static final TbId ON_SHIP = TbId.talkbox("on_ship");
    public static final TbId SHIP_NEAR = TbId.talkbox("ship_near");
    public static final TbId SHIP_MOVING = TbId.talkbox("ship_moving");
    public static final TbId PILOT_TO = TbId.talkbox("pilot_to");

    private BehaviorLogic() {}

    public static synchronized void registerAll() {
        action(WALK_TO, WalkToAction::parse);
        action(FOLLOW, FollowAction::parse);
        action(LEAD, LeadAction::parse);
        action(ALLY, AllyAction::parse);
        action(STOP_MOVING, StopMovingAction::parse);
        action(STOP_FOLLOWING, StopMovingAction::parse);
        action(GO_HOME, GoHomeAction::parse);
        action(SET_HOME, SetHomeAction::parse);
        action(SET_IDLE, SetIdleAction::parse);
        condition(NPC_ACTIVITY, NpcActivityCondition::parse);
        condition(NPC_ALIVE, NpcAliveCondition::parse);
        condition(SCHEDULE, ScheduleCondition::parse);
        condition(VOYAGE, VoyageCondition::parse);
        condition(ON_SHIP, OnShipCondition::parse);
        condition(SHIP_NEAR, ShipNearCondition::parse);
        condition(SHIP_MOVING, ShipMovingCondition::parse);
        action(PILOT_TO, PilotToAction::parse);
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
