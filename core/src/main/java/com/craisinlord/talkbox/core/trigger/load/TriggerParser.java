package com.craisinlord.talkbox.core.trigger.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.load.parse.StableKeys;
import com.craisinlord.talkbox.core.trigger.TriggerBusy;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerScope;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class TriggerParser {
    public static final int MAX_TRIGGERS = 256;
    public static final double MAX_SECONDS = 7 * 24 * 3600;
    public static final double DEFAULT_EXPIRE_SECONDS = 30;
    public static final int TICKS_PER_SECOND = 20;
    public static final int MAX_CONSUME = 64;

    private static final String[] SET_FIELDS = {JsonFields.SCHEMA, FormatChain.FIELD, "triggers"};
    private static final String[] TRIGGER_FIELDS = {
        "id", "event", "if", "once", "cooldown", "max_per_day", "scope", "priority", "busy", "expire", "delay",
        "start", "npc", "require_npc", "speaker", "actions", "consume", "when_calm", "inside"
    };

    private final LogicReader logic;

    public TriggerParser(LogicReader logic) {
        this.logic = logic;
    }

    public TriggerSet parse(TbId id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, SET_FIELDS);
        JsonArray array = JsonFields.array(fields.require("triggers"), fields.at("triggers"));
        if (array.size() > MAX_TRIGGERS) {
            throw fields.at("triggers").fail("A trigger set may hold at most " + MAX_TRIGGERS + " triggers");
        }
        List<TriggerDefinition> triggers = new ArrayList<>(array.size());
        List<String> unnamedKeys = StableKeys.assign(array, StableKeys::trigger);
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = fields.at("triggers").at(i);
            TriggerDefinition trigger = trigger(array.get(i), unnamedKeys.get(i), at);
            if (!keys.add(trigger.key())) {
                at.at("id").error("Duplicate trigger id '" + trigger.key() + "'; this trigger is ignored");
                continue;
            }
            triggers.add(trigger);
        }
        TriggerSet set = new TriggerSet(id, fields.optInt(FormatChain.FIELD, FormatChain.FIRST_FORMAT), triggers);
        fields.finish();
        return set;
    }

    private TriggerDefinition trigger(JsonElement json, String unnamedKey, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, TRIGGER_FIELDS);
        boolean explicitId = fields.has("id");
        String key = Keys.keyOr(fields, StableKeys.FIELD, unnamedKey);
        TriggerEvent event = TriggerEventParser.parse(fields.require("event"), fields.at("event"));
        boolean itemUse = event instanceof TriggerEvent.ItemUse;
        int maxPerDay = fields.optInt("max_per_day", TriggerDefinition.UNLIMITED_PER_DAY);
        if (maxPerDay < 0) {
            throw fields.at("max_per_day").fail("Must be 0 (unlimited) or more");
        }
        int consume = fields.optInt("consume", 0);
        if (consume < 0 || consume > MAX_CONSUME) {
            throw fields.at("consume").fail("Must be between 0 and " + MAX_CONSUME);
        }
        TriggerDefinition trigger = new TriggerDefinition(
                key,
                explicitId,
                event,
                fields.condition("if", logic),
                fields.optBool("once", false),
                seconds(fields, "cooldown", 0),
                maxPerDay,
                scope(fields),
                fields.optInt("priority", 0),
                busy(fields, itemUse ? TriggerBusy.SKIP : TriggerBusy.QUEUE),
                seconds(fields, "expire", DEFAULT_EXPIRE_SECONDS),
                seconds(fields, "delay", 0),
                start(fields),
                fields.optId("npc"),
                fields.optBool("require_npc", false),
                fields.optId("speaker"),
                fields.actions("actions", logic),
                consume,
                fields.optBool("when_calm", false),
                inside(fields));
        fields.finish();
        return trigger;
    }

    private static String inside(ContentFields fields) throws ContentException {
        if (!fields.has("inside")) {
            return null;
        }
        String structure = fields.requireString("inside").trim();
        boolean tag = structure.startsWith("#");
        TbId id = JsonFields.parseId(tag ? structure.substring(1) : structure, "minecraft", fields.at("inside"));
        return tag ? "#" + id : id.toString();
    }

    private static Target start(ContentFields fields) throws ContentException {
        Target target = fields.optTarget("start");
        if (target == null || target instanceof Target.Dialogue || target instanceof Target.Sequence) {
            return target;
        }
        throw fields.at("start").fail("A trigger can only start \"@dialogue:<id>[#node]\" or \"@sequence:<id>\" but found '" + target + "'");
    }

    private static TriggerScope scope(ContentFields fields) throws ContentException {
        String name = fields.optString("scope", "player").trim().toLowerCase(Locale.ROOT);
        switch (name) {
            case "player":
                return TriggerScope.PLAYER;
            case "world":
                return TriggerScope.WORLD;
            default:
                throw fields.at("scope").fail("Unknown scope '" + name + "'; expected \"player\" or \"world\"");
        }
    }

    private static TriggerBusy busy(ContentFields fields, TriggerBusy fallback) throws ContentException {
        if (!fields.has("busy")) {
            return fallback;
        }
        String name = fields.requireString("busy").trim().toLowerCase(Locale.ROOT);
        switch (name) {
            case "queue":
                return TriggerBusy.QUEUE;
            case "skip":
                return TriggerBusy.SKIP;
            case "interrupt":
                return TriggerBusy.INTERRUPT;
            default:
                throw fields.at("busy").fail("Unknown busy policy '" + name + "'; expected queue, skip or interrupt");
        }
    }

    private static int seconds(ContentFields fields, String key, double fallback) throws ContentException {
        double value = fields.optDouble(key, fallback);
        if (value < 0 || value > MAX_SECONDS) {
            throw fields.at(key).fail("Must be between 0 and " + (long) MAX_SECONDS + " seconds");
        }
        return ticks(value);
    }

    static int ticks(double seconds) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, Math.round(seconds * TICKS_PER_SECOND)));
    }
}
