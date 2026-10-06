package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.quest.def.QuestClock;
import com.craisinlord.talkbox.core.quest.def.QuestDuration;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.LinkedHashSet;
import java.util.Set;

final class ResumeParser {
    private static final String[] OFFER_FIELDS = {"prompt", "continue", "restart"};

    private final LineParser lines;

    ResumeParser(LogicReader logic, CueParser cues) {
        this.lines = new LineParser(logic, cues);
    }

    ResumeSettings parse(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "from", "mode", "expires", "checkpoints", "bridge", "bridge_node", "prompt", "continue",
                "restart");
        String fromName = fields.optString("from", ResumeSettings.From.LINE.serializedName());
        ResumeSettings.From from = ResumeSettings.From.byName(fromName).orElseThrow(() -> ctx.at("from").fail("Unknown \"from\" '" + fromName
                + "'; expected " + String.join(", ", ResumeSettings.From.names())));
        String modeName = fields.optString("mode", ResumeSettings.Mode.AUTO.serializedName());
        ResumeSettings.Mode mode = ResumeSettings.Mode.byName(modeName).orElseThrow(() -> ctx.at("mode").fail("Unknown \"mode\" '" + modeName
                + "'; expected " + String.join(", ", ResumeSettings.Mode.names())));
        Set<String> checkpoints = fields.has("checkpoints") ? checkpoints(fields.get("checkpoints"), fields.at("checkpoints")) : Set.of();
        if (from == ResumeSettings.From.CHECKPOINT && checkpoints.isEmpty()) {
            ctx.warn("\"from\": \"checkpoint\" needs \"checkpoints\"; without any, nothing is ever resumed");
        }
        if (from != ResumeSettings.From.CHECKPOINT && !checkpoints.isEmpty()) {
            fields.at("checkpoints").warn("\"checkpoints\" only applies with \"from\": \"checkpoint\"");
        }
        if (mode == ResumeSettings.Mode.AUTO) {
            for (String field : OFFER_FIELDS) {
                if (fields.has(field)) {
                    fields.at(field).warn("\"" + field + "\" only applies with \"mode\": \"offer\"");
                }
            }
        }
        ResumeSettings settings = new ResumeSettings(from, mode,
                fields.has("expires") ? expires(fields.get("expires"), fields.at("expires")) : 0,
                checkpoints,
                fields.has("bridge") ? bridge(fields.get("bridge"), fields.at("bridge")) : null,
                fields.has("bridge_node") ? Keys.requireValid(fields.requireString("bridge_node"), "node name", fields.at("bridge_node")) : null,
                fields.optText("prompt"),
                fields.optText("continue"),
                fields.optText("restart"));
        fields.finish();
        return settings;
    }

    private Line bridge(JsonElement json, ParseContext ctx) throws ContentException {
        return lines.parse(json, ResumeSettings.BRIDGE_KEY, null, ctx);
    }

    private static long expires(JsonElement json, ParseContext ctx) throws ContentException {
        long ticks = QuestDuration.amount(json, QuestClock.GAME, ctx);
        if (ticks <= 0) {
            throw ctx.fail("\"expires\" must be greater than zero");
        }
        return ticks;
    }

    private static Set<String> checkpoints(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        Set<String> result = new LinkedHashSet<>();
        for (int i = 0; i < array.size(); i++) {
            result.add(Keys.requireValid(JsonFields.asString(array.get(i), ctx.at(i)), "node name", ctx.at(i)));
        }
        return result;
    }
}
