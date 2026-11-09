package com.craisinlord.talkbox.core.api.text;

import com.craisinlord.talkbox.core.api.logic.TalkboxContext;

@FunctionalInterface
public interface TextTag {
    String replace(TagValues values, TalkboxContext context);
}
