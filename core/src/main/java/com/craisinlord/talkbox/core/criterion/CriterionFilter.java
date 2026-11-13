package com.craisinlord.talkbox.core.criterion;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.logic.expr.ValueOps;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Objects;

public record CriterionFilter(CriterionType type, TbId npc, TbId dialogue, String node, TbId quest, VariableRef flag, Value value) {
    public static final String NPC = "npc";
    public static final String DIALOGUE = "dialogue";
    public static final String NODE = "node";
    public static final String QUEST = "quest";
    public static final String FLAG = "flag";
    public static final String VALUE = "value";

    public CriterionFilter {
        Objects.requireNonNull(type, "type");
        if (type == CriterionType.FLAG_SET && flag == null) {
            throw new IllegalArgumentException(type.id() + " needs a '" + FLAG + "'");
        }
        if (npc != null && flag != null && flag.scope() != VariableScope.NPC) {
            throw new IllegalArgumentException("'" + NPC + "' only works with an npc.* flag, but the flag is " + flag);
        }
    }

    public static CriterionFilter parse(CriterionType type, JsonObject json) {
        for (String key : json.keySet()) {
            if (!type.fields().contains(key)) {
                throw new IllegalArgumentException("Unknown condition '" + key + "' for " + type.id()
                        + Suggestions.didYouMean(key, type.fields()));
            }
        }
        return new CriterionFilter(type, id(json, NPC), id(json, DIALOGUE), text(json, NODE), id(json, QUEST), flag(json), value(json));
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        put(json, NPC, npc);
        put(json, DIALOGUE, dialogue);
        put(json, NODE, node);
        put(json, QUEST, quest);
        put(json, FLAG, flag);
        if (value instanceof Value.Bool bool) {
            json.addProperty(VALUE, bool.value());
        } else if (value instanceof Value.Num number) {
            json.addProperty(VALUE, number.value());
        } else if (value != null) {
            json.addProperty(VALUE, value.asString());
        }
        return json;
    }

    public boolean matches(CriterionEvent event) {
        if (event.type() != type) {
            return false;
        }
        if (event instanceof CriterionEvent.TalkedTo talked) {
            return allows(npc, talked.npc()) && allows(dialogue, talked.dialogue());
        }
        if (event instanceof CriterionEvent.NodeReached reached) {
            return allows(dialogue, reached.dialogue()) && allows(node, reached.node()) && allows(npc, reached.npc());
        }
        if (event instanceof CriterionEvent.QuestCompleted completed) {
            return allows(quest, completed.quest());
        }
        if (event instanceof CriterionEvent.FlagSet set) {
            return flag.equals(set.flag()) && allows(npc, set.npc())
                    && (value == null ? set.value().asBoolean() : ValueOps.equal(set.value(), value));
        }
        return false;
    }

    private static boolean allows(Object wanted, Object actual) {
        return wanted == null || wanted.equals(actual);
    }

    private static void put(JsonObject json, String key, Object value) {
        if (value != null) {
            json.addProperty(key, value.toString());
        }
    }

    private static String text(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString() || element.getAsString().isEmpty()) {
            throw new IllegalArgumentException("'" + key + "' must be a non-empty string, but is " + element);
        }
        return element.getAsString();
    }

    private static TbId id(JsonObject json, String key) {
        String text = text(json, key);
        if (text == null) {
            return null;
        }
        TbId id = text.indexOf(':') < 0 ? null : TbId.tryParse(text, TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            throw new IllegalArgumentException("'" + key + "' must be a full id such as mypack:name, but is '" + text + "'");
        }
        return id;
    }

    private static VariableRef flag(JsonObject json) {
        String text = text(json, FLAG);
        if (text == null) {
            return null;
        }
        VariableRef ref = VariableRef.parse(text, VariableScope.PLAYER);
        if (ref.scope() == VariableScope.SESSION) {
            throw new IllegalArgumentException("Session variables end with the conversation and cannot be used in an advancement: '" + text + "'");
        }
        return ref;
    }

    private static Value value(JsonObject json) {
        JsonElement element = json.get(VALUE);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive()) {
            throw new IllegalArgumentException("'" + VALUE + "' must be true, false, a number or a string, but is " + element);
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isBoolean()) {
            return Value.of(primitive.getAsBoolean());
        }
        return primitive.isNumber() ? Value.of(primitive.getAsDouble()) : Value.of(primitive.getAsString());
    }
}
