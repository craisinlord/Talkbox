package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.google.gson.JsonObject;

public interface CategoryLoader<T> {
    String category();

    Class<T> type();

    T parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException;

    default FormatChain formats() {
        return FormatChain.NONE;
    }

    default void validate(T value, ContentSet content, ParseContext ctx) {}
}
