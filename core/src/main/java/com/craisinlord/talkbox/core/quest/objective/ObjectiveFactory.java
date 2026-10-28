package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonObject;

@FunctionalInterface
public interface ObjectiveFactory {
    ObjectiveLogic parse(JsonObject json, ParseContext ctx) throws ContentException;
}
