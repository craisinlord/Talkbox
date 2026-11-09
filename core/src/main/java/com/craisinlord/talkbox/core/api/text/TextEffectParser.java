package com.craisinlord.talkbox.core.api.text;

@FunctionalInterface
public interface TextEffectParser {
    TextEffect create(TagValues values);
}
