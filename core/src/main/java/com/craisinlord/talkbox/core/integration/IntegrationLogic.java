package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.ability.CurioCondition;
import com.craisinlord.talkbox.core.ability.KnowsMagicCondition;
import com.craisinlord.talkbox.core.ability.MaxManaCondition;
import com.craisinlord.talkbox.core.ability.OpenBookAction;
import com.craisinlord.talkbox.core.ability.TeachMagicAction;
import com.craisinlord.talkbox.core.team.InTeamCondition;
import com.craisinlord.talkbox.core.ability.WaystoneCondition;
import com.craisinlord.talkbox.core.ability.WorldTierCondition;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.ExternalQuestAction.TaskMode;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.trade.currency.CurrencyIds;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class IntegrationLogic {
    public static final String FTB_QUESTS = "ftbquests";
    public static final String EMBERS_QUESTING = "embers_questing";
    public static final String ANTOS = "antos";

    private static final String FTB_NAME = "FTB Quests";
    private static final String EMBERS_NAME = "Ember's Questing";
    private static final String ANTOS_NAME = "AntOS";

    private static final Map<TbId, ConditionFactory> CONDITIONS = conditions();
    private static final Map<TbId, ActionFactory> ACTIONS = actions();

    private IntegrationLogic() {}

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
        if (registry.isFrozen()) {
            return;
        }
        for (Map.Entry<TbId, T> entry : entries.entrySet()) {
            if (!registry.contains(entry.getKey())) {
                registry.register(entry.getKey(), entry.getValue());
            }
        }
    }

    private static Map<TbId, ConditionFactory> conditions() {
        Map<TbId, ConditionFactory> map = new LinkedHashMap<>();
        map.put(TbId.talkbox("ftb_quest"), ExternalQuestCondition.factory(
                new ExternalQuestCondition.Spec(FTB_QUESTS, FTB_NAME, "quest", true, false)));
        map.put(TbId.talkbox("embers_quest"), ExternalQuestCondition.factory(
                new ExternalQuestCondition.Spec(EMBERS_QUESTING, EMBERS_NAME, "quest", true, true)));
        map.put(TbId.talkbox("antos_task"), ExternalQuestCondition.factory(
                new ExternalQuestCondition.Spec(ANTOS, ANTOS_NAME, "task", false, false)));
        map.put(TbId.talkbox("external_quest"), ExternalQuestCondition.generic());
        map.put(TbId.talkbox("currency"), CurrencyCondition::parseGeneric);
        map.put(TbId.talkbox("antcoins"), CurrencyCondition.fixed(CurrencyIds.ANTCOINS));
        map.put(TbId.talkbox("waystone_activated"), WaystoneCondition::parse);
        map.put(TbId.talkbox("wears_curio"), CurioCondition::parse);
        map.put(TbId.talkbox("in_team"), InTeamCondition::parse);
        map.put(TbId.talkbox("world_tier"), WorldTierCondition::parse);
        map.put(TbId.talkbox("knows_glyph"), KnowsMagicCondition::parseGlyph);
        map.put(TbId.talkbox("knows_spell"), KnowsMagicCondition::parseSpell);
        map.put(TbId.talkbox("max_mana"), MaxManaCondition::parse);
        return Collections.unmodifiableMap(map);
    }

    private static Map<TbId, ActionFactory> actions() {
        Map<TbId, ActionFactory> map = new LinkedHashMap<>();
        map.put(TbId.talkbox("ftb_complete"), quest(FTB_QUESTS, FTB_NAME, ExternalQuestOp.COMPLETE, "quest", false, TaskMode.OPTIONAL, false));
        map.put(TbId.talkbox("ftb_progress"), quest(FTB_QUESTS, FTB_NAME, ExternalQuestOp.PROGRESS, "quest", false, TaskMode.REQUIRED, true));
        map.put(TbId.talkbox("ftb_reset"), quest(FTB_QUESTS, FTB_NAME, ExternalQuestOp.RESET, "quest", false, TaskMode.OPTIONAL, false));
        map.put(TbId.talkbox("embers_accept"), quest(EMBERS_QUESTING, EMBERS_NAME, ExternalQuestOp.ACCEPT, "quest", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("embers_complete"), quest(EMBERS_QUESTING, EMBERS_NAME, ExternalQuestOp.COMPLETE, "quest", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("embers_fail"), quest(EMBERS_QUESTING, EMBERS_NAME, ExternalQuestOp.FAIL, "quest", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("embers_reset"), quest(EMBERS_QUESTING, EMBERS_NAME, ExternalQuestOp.RESET, "quest", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("embers_progress"), quest(EMBERS_QUESTING, EMBERS_NAME, ExternalQuestOp.PROGRESS, "quest", true, TaskMode.REQUIRED, true));
        map.put(TbId.talkbox("antos_grant_task"), quest(ANTOS, ANTOS_NAME, ExternalQuestOp.GRANT, "task", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("antos_unlock_archive"), quest(ANTOS, ANTOS_NAME, ExternalQuestOp.UNLOCK, "entry", true, TaskMode.NONE, false));
        map.put(TbId.talkbox("external_quest_action"), ExternalQuestAction.generic());
        map.put(TbId.talkbox("give_currency"), CurrencyActions.generic(true));
        map.put(TbId.talkbox("take_currency"), CurrencyActions.generic(false));
        map.put(TbId.talkbox("give_antcoins"), CurrencyActions.fixed(CurrencyIds.ANTCOINS, true));
        map.put(TbId.talkbox("take_antcoins"), CurrencyActions.fixed(CurrencyIds.ANTCOINS, false));
        map.put(TbId.talkbox("open_book"), OpenBookAction::parse);
        map.put(TbId.talkbox("unlock_glyph"), TeachMagicAction::parseGlyph);
        map.put(TbId.talkbox("learn_spell"), TeachMagicAction::parseSpell);
        return Collections.unmodifiableMap(map);
    }

    private static ActionFactory quest(String system, String name, String verb, String questKey, boolean questRequired, TaskMode task,
            boolean amount) {
        return ExternalQuestAction.factory(new ExternalQuestAction.Spec(system, name, verb, questKey, questRequired, task, amount));
    }
}
