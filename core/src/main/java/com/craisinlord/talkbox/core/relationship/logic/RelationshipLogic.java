package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;

public final class RelationshipLogic {
    public static final TbId AFFINITY = TbId.talkbox("affinity");
    public static final TbId RELATIONSHIP = TbId.talkbox("relationship");
    public static final TbId AFFINITY_TIER = TbId.talkbox("affinity_tier");
    public static final TbId REPUTATION = TbId.talkbox("reputation");
    public static final TbId REPUTATION_TIER = TbId.talkbox("reputation_tier");
    public static final TbId GIFTED_TODAY = TbId.talkbox("gifted_today");
    public static final TbId ADD_AFFINITY = TbId.talkbox("add_affinity");
    public static final TbId SET_AFFINITY = TbId.talkbox("set_affinity");
    public static final TbId SET_RELATIONSHIP = TbId.talkbox("set_relationship");
    public static final TbId RESET_AFFINITY = TbId.talkbox("reset_affinity");
    public static final TbId ADD_REPUTATION = TbId.talkbox("add_reputation");
    public static final TbId SET_REPUTATION = TbId.talkbox("set_reputation");

    private RelationshipLogic() {}

    public static synchronized void registerAll() {
        condition(AFFINITY, AffinityCondition::parse);
        condition(RELATIONSHIP, AffinityCondition::parse);
        condition(AFFINITY_TIER, AffinityTierCondition::parse);
        condition(REPUTATION, ReputationCondition::parse);
        condition(REPUTATION_TIER, ReputationTierCondition::parse);
        condition(GIFTED_TODAY, GiftedTodayCondition::parse);
        action(ADD_AFFINITY, AddAffinityAction::parse);
        action(SET_AFFINITY, SetAffinityAction::parse);
        action(SET_RELATIONSHIP, SetAffinityAction::parse);
        action(RESET_AFFINITY, ResetAffinityAction::parse);
        action(ADD_REPUTATION, AddReputationAction::parse);
        action(SET_REPUTATION, SetReputationAction::parse);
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
