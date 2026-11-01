package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

final class EmbersIds {
    static final String TALK_TASK = "talkbox:talk/";
    static final String NODE_TASK = "talkbox:node/";
    static final String FLAG_CONDITION = "talkbox:flag/";
    static final String SET_FLAG = "talkbox:set_flag/";
    static final String CLEAR_FLAG = "talkbox:clear_flag/";
    static final String SET_VARIABLE = "talkbox:set_variable/";
    static final String ADD_VARIABLE = "talkbox:add_variable/";
    static final String QUEST_CONDITION = "talkbox:quest/";
    static final String QUEST_TASK = "talkbox:quest/";

    private EmbersIds() {}

    record RewardOp(Kind kind, String variable, String value) {
        enum Kind { SET_FLAG, CLEAR_FLAG, SET_VARIABLE, ADD_VARIABLE }

        boolean apply(UUID player) {
            return switch (kind) {
                case SET_FLAG -> TalkboxServerApi.setFlag(player, variable, true);
                case CLEAR_FLAG -> TalkboxServerApi.setFlag(player, variable, false);
                case SET_VARIABLE -> TalkboxServerApi.setVariable(player, variable, literal(value));
                case ADD_VARIABLE -> TalkboxServerApi.addToVariable(player, variable, Double.parseDouble(value));
            };
        }
    }

    static Optional<String> talkTask(TbId npc) {
        return npc == null ? Optional.empty() : valid(TALK_TASK + npc.namespace() + "/" + npc.path());
    }

    static Optional<String> nodeTask(TbId dialogue, String node) {
        if (dialogue == null || node == null || node.isBlank()) {
            return Optional.empty();
        }
        return valid(NODE_TASK + dialogue.namespace() + "/" + dialogue.path() + "/" + node.trim().toLowerCase(Locale.ROOT));
    }

    static Optional<RewardOp> reward(String id) {
        if (id == null) {
            return Optional.empty();
        }
        if (id.startsWith(SET_FLAG)) {
            return variableOnly(RewardOp.Kind.SET_FLAG, id.substring(SET_FLAG.length()));
        }
        if (id.startsWith(CLEAR_FLAG)) {
            return variableOnly(RewardOp.Kind.CLEAR_FLAG, id.substring(CLEAR_FLAG.length()));
        }
        if (id.startsWith(SET_VARIABLE)) {
            return withValue(RewardOp.Kind.SET_VARIABLE, id.substring(SET_VARIABLE.length()));
        }
        if (id.startsWith(ADD_VARIABLE)) {
            Optional<RewardOp> op = withValue(RewardOp.Kind.ADD_VARIABLE, id.substring(ADD_VARIABLE.length()));
            return op.filter(found -> number(found.value()) != null);
        }
        return Optional.empty();
    }

    static Optional<String> questTask(TbId quest, QuestChangeKind kind) {
        if (quest == null || kind == null) {
            return Optional.empty();
        }
        return valid(QUEST_TASK + quest.namespace() + "/" + quest.path() + "/" + kind.key());
    }

    static boolean testQuest(UUID player, String id) {
        if (player == null || id == null || !id.startsWith(QUEST_CONDITION)) {
            return false;
        }
        String rest = id.substring(QUEST_CONDITION.length()).trim();
        int atLeast = rest.indexOf(">=");
        int equals = rest.indexOf('=');
        String path = atLeast >= 0 ? rest.substring(0, atLeast) : equals >= 0 ? rest.substring(0, equals) : rest;
        TbId quest = questId(path.trim());
        if (quest == null) {
            return false;
        }
        if (atLeast >= 0) {
            Double wanted = number(rest.substring(atLeast + 2).trim());
            return wanted != null && TalkboxServerApi.questCompletions(player, quest) >= wanted;
        }
        Optional<QuestState> state = TalkboxServerApi.questState(player, quest);
        if (equals < 0) {
            return state.map(s -> s == QuestState.TURNED_IN).orElse(false) || TalkboxServerApi.questCompletions(player, quest) > 0;
        }
        String expected = rest.substring(equals + 1).trim();
        return state.map(s -> s.serializedName().equals(expected)).orElse(false);
    }

    private static TbId questId(String path) {
        int slash = path.indexOf('/');
        if (slash <= 0 || slash == path.length() - 1) {
            return null;
        }
        return TbId.tryParse(path.substring(0, slash) + ":" + path.substring(slash + 1), TbId.DEFAULT_NAMESPACE);
    }

    static boolean testFlag(UUID player, String id) {
        if (player == null || id == null || !id.startsWith(FLAG_CONDITION)) {
            return false;
        }
        String rest = id.substring(FLAG_CONDITION.length()).trim();
        int equals = rest.indexOf('=');
        if (equals < 0) {
            return !rest.isEmpty() && TalkboxServerApi.flag(player, rest);
        }
        String variable = rest.substring(0, equals).trim();
        String expected = rest.substring(equals + 1).trim();
        if (variable.isEmpty()) {
            return false;
        }
        Optional<Value> current = TalkboxServerApi.variable(player, variable);
        if (current.isEmpty()) {
            return expected.isEmpty();
        }
        Double wanted = number(expected);
        if (wanted != null && number(current.get().asString()) != null) {
            return current.get().asNumber() == wanted;
        }
        return current.get().asString().equals(expected);
    }

    private static Optional<RewardOp> variableOnly(RewardOp.Kind kind, String variable) {
        return variable.isEmpty() ? Optional.empty() : Optional.of(new RewardOp(kind, variable, null));
    }

    private static Optional<RewardOp> withValue(RewardOp.Kind kind, String rest) {
        int slash = rest.lastIndexOf('/');
        if (slash <= 0 || slash == rest.length() - 1) {
            return Optional.empty();
        }
        return Optional.of(new RewardOp(kind, rest.substring(0, slash), rest.substring(slash + 1)));
    }

    private static Value literal(String text) {
        if (text.equals("true")) {
            return Value.TRUE;
        }
        if (text.equals("false")) {
            return Value.FALSE;
        }
        Double number = number(text);
        return number != null ? Value.of(number) : Value.of(text);
    }

    private static Double number(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            double value = Double.parseDouble(text);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Optional<String> valid(String id) {
        int colon = id.indexOf(':');
        for (int i = colon + 1; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/';
            if (!ok) {
                return Optional.empty();
            }
        }
        return Optional.of(id);
    }
}
