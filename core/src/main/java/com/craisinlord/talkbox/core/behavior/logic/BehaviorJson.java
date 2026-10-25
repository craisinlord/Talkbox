package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.Then;
import com.google.gson.JsonObject;

final class BehaviorJson {
    private BehaviorJson() {}

    static TbId npc(JsonObject obj, ParseContext ctx) throws ContentException {
        return JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx);
    }

    static Then then(JsonObject obj, Then fallback, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "then")) {
            return fallback;
        }
        String name = JsonFields.requireToken(obj, "then", ctx);
        Then then = Then.byName(name);
        if (then == null) {
            throw ctx.at("then").fail("Unknown \"then\" '" + name + "'; expected stay, resume or home");
        }
        return then;
    }

    static String npcLabel(TbId npc) {
        return npc == null ? "the NPC" : npc.toString();
    }
}
