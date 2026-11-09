package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.trigger.TriggerMatcher;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.google.gson.JsonObject;

public final class AddonBarks {
    public static final String RADIUS = "radius";

    private AddonBarks() {}

    public static BarkTriggerSpec parse(TbId type, TriggerTypeParser parser, JsonObject json, double radius, ParseContext ctx)
            throws ContentException {
        JsonObject own = json.deepCopy();
        own.remove(RADIUS);
        try {
            TriggerMatcher matcher = AddonLogic.parsed(type, parser.parse(own, ctx), ctx);
            return new BarkTriggerSpec.Addon(type, matcher, matcher.specificity(), radius);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.BARK_TRIGGER, type, e);
            throw ctx.fail("The bark trigger " + type + " of the mod '" + type.namespace() + "' could not be read: " + e);
        }
    }

    public static boolean matches(TbId type, TriggerMatcher matcher, Object payload) {
        try {
            return matcher.matches(payload);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.BARK_TRIGGER, type, e);
            return false;
        }
    }
}
