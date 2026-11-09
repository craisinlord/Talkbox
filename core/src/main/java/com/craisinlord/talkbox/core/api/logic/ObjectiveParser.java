package com.craisinlord.talkbox.core.api.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonObject;

@FunctionalInterface
public interface ObjectiveParser {
    TalkboxObjective parse(JsonObject json, ParseContext context) throws ContentException;
}
