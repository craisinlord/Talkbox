package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.api.TbId;

public final class QuestObjectives {
    public static final String MINECRAFT = "minecraft";
    public static final Registry<ObjectiveFactory> TYPES = new Registry<>("quest_objective");

    public static final TbId COLLECT = TbId.talkbox("collect");
    public static final TbId HAND_IN = TbId.talkbox("hand_in");
    public static final TbId KILL = TbId.talkbox("kill");
    public static final TbId TALK_TO = TbId.talkbox("talk_to");
    public static final TbId REACH_NODE = TbId.talkbox("reach_node");
    public static final TbId VISIT = TbId.talkbox("visit");
    public static final TbId ADVANCEMENT = TbId.talkbox("advancement");
    public static final TbId CRAFT = TbId.talkbox("craft");
    public static final TbId INTERACT_BLOCK = TbId.talkbox("interact_block");
    public static final TbId CONDITION = TbId.talkbox("condition");
    public static final TbId CUSTOM = TbId.talkbox("custom");

    private QuestObjectives() {}

    public static synchronized void registerBuiltins() {
        register(COLLECT, CollectObjective::parse);
        register(HAND_IN, HandInObjective::parse);
        register(KILL, KillObjective::parse);
        register(TALK_TO, TalkToObjective::parse);
        register(REACH_NODE, ReachNodeObjective::parse);
        register(VISIT, VisitObjective::parse);
        register(ADVANCEMENT, AdvancementObjective::parse);
        register(CRAFT, CraftObjective::parse);
        register(INTERACT_BLOCK, InteractBlockObjective::parse);
        register(CONDITION, ConditionObjective::parse);
        register(CUSTOM, CustomObjective::parse);
    }

    private static void register(TbId id, ObjectiveFactory factory) {
        if (!TYPES.contains(id)) {
            TYPES.register(id, factory);
        }
    }
}
