package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.google.gson.JsonElement;
import java.util.List;

public interface LogicReader {
    LogicReader REGISTRIES = new LogicReader() {
        @Override
        public Condition condition(JsonElement json, ParseContext ctx) throws ContentException {
            return LogicParsing.parseCondition(json, ctx);
        }

        @Override
        public List<Action> actions(JsonElement json, ParseContext ctx) throws ContentException {
            return LogicParsing.parseActions(json, ctx);
        }
    };

    Condition condition(JsonElement json, ParseContext ctx) throws ContentException;

    List<Action> actions(JsonElement json, ParseContext ctx) throws ContentException;
}
