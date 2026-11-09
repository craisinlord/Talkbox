package com.craisinlord.talkbox.core.api.trigger;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonObject;

@FunctionalInterface
public interface TriggerTypeParser {
    TriggerMatcher parse(JsonObject json, ParseContext context) throws ContentException;
}
