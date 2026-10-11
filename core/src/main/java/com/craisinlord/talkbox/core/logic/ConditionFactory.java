package com.craisinlord.talkbox.core.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonElement;

@FunctionalInterface
public interface ConditionFactory {
    Condition parse(JsonElement json, ParseContext ctx) throws ContentException;
}
