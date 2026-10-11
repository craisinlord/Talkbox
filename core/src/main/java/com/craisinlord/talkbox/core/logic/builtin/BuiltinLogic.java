package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BuiltinLogic {
    private static final Map<TbId, ConditionFactory> CONDITIONS = conditions();
    private static final Map<TbId, ActionFactory> ACTIONS = actions();

    private BuiltinLogic() {}

    public static synchronized void registerAll() {
        registerInto(TalkboxRegistries.CONDITIONS, CONDITIONS);
        registerInto(TalkboxRegistries.ACTIONS, ACTIONS);
    }

    public static Map<TbId, ConditionFactory> conditionFactories() {
        return CONDITIONS;
    }

    public static Map<TbId, ActionFactory> actionFactories() {
        return ACTIONS;
    }

    private static <T> void registerInto(Registry<T> registry, Map<TbId, T> entries) {
        for (Map.Entry<TbId, T> entry : entries.entrySet()) {
            if (!registry.contains(entry.getKey())) {
                registry.register(entry.getKey(), entry.getValue());
            }
        }
    }

    private static Map<TbId, ConditionFactory> conditions() {
        Map<TbId, ConditionFactory> map = new LinkedHashMap<>();
        map.put(TbId.talkbox("all"), AllCondition::parse);
        map.put(TbId.talkbox("any"), AnyCondition::parse);
        map.put(TbId.talkbox("not"), NotCondition::parse);
        map.put(TbId.talkbox("expression"), ExpressionCondition::parse);
        map.put(TbId.talkbox("first_meeting"), FirstMeetingCondition::parse);
        map.put(TbId.talkbox("has_met"), HasMetCondition::parse);
        map.put(TbId.talkbox("times_talked"), TimesTalkedCondition::parse);
        map.put(TbId.talkbox("seen_node"), SeenNodeCondition::parse);
        map.put(TbId.talkbox("node_visits"), NodeVisitsCondition::parse);
        map.put(TbId.talkbox("choice_taken"), ChoiceTakenCondition::parse);
        map.put(TbId.talkbox("has_resume_point"), HasResumePointCondition::parse);
        map.put(TbId.talkbox("flag"), FlagCondition::parse);
        map.put(TbId.talkbox("counter"), VariableCondition::parse);
        map.put(TbId.talkbox("variable"), VariableCondition::parse);
        map.put(TbId.talkbox("has_item"), HasItemCondition::parse);
        map.put(TbId.talkbox("advancement"), AdvancementCondition::parse);
        map.put(TbId.talkbox("killed"), KilledCondition::parse);
        map.put(TbId.talkbox("statistic"), StatisticCondition::parse);
        map.put(TbId.talkbox("scoreboard"), ScoreboardCondition::parse);
        map.put(TbId.talkbox("time"), TimeCondition::parse);
        map.put(TbId.talkbox("day"), DayCondition::parse);
        map.put(TbId.talkbox("weather"), WeatherCondition::parse);
        map.put(TbId.talkbox("dimension"), DimensionCondition::parse);
        map.put(TbId.talkbox("biome"), BiomeCondition::parse);
        map.put(TbId.talkbox("xp_level"), XpLevelCondition::parse);
        map.put(TbId.talkbox("random"), RandomCondition::parse);
        map.put(TbId.talkbox("predicate"), PredicateCondition::parse);
        map.put(TbId.talkbox("mod_loaded"), ModLoadedCondition::parse);
        map.put(TbId.talkbox("distance"), DistanceCondition::parse);
        return Collections.unmodifiableMap(map);
    }

    private static Map<TbId, ActionFactory> actions() {
        Map<TbId, ActionFactory> map = new LinkedHashMap<>();
        map.put(TbId.talkbox("set_flag"), SetVariableAction::parseFlag);
        map.put(TbId.talkbox("set_variable"), SetVariableAction::parseVariable);
        map.put(TbId.talkbox("add"), AddVariableAction::parse);
        map.put(TbId.talkbox("add_counter"), AddVariableAction::parse);
        map.put(TbId.talkbox("remove_variable"), RemoveVariableAction::parse);
        map.put(TbId.talkbox("give_item"), GiveItemAction::parse);
        map.put(TbId.talkbox("take_item"), TakeItemAction::parse);
        map.put(TbId.talkbox("give_loot"), GiveLootAction::parse);
        map.put(TbId.talkbox("give_loot_table"), GiveLootAction::parse);
        map.put(TbId.talkbox("give_xp"), GiveXpAction::parse);
        map.put(TbId.talkbox("run_command"), RunCommandAction::parse);
        map.put(TbId.talkbox("run_function"), RunFunctionAction::parse);
        map.put(TbId.talkbox("play_sound"), PlaySoundAction::parse);
        map.put(TbId.talkbox("grant_advancement"), GrantAdvancementAction::parse);
        map.put(TbId.talkbox("toast"), ToastAction::parse);
        map.put(TbId.talkbox("gesture"), NpcAnimationAction::parseGesture);
        map.put(TbId.talkbox("emote"), NpcAnimationAction::parseEmote);
        map.put(TbId.talkbox("wait"), WaitAction::parse);
        map.put(TbId.talkbox("end"), EndAction::parse);
        map.put(TbId.talkbox("clear_resume"), ClearResumeAction::parse);
        map.put(TbId.talkbox("sequence"), SequenceAction::parse);
        return Collections.unmodifiableMap(map);
    }
}
