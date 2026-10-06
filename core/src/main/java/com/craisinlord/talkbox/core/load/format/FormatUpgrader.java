package com.craisinlord.talkbox.core.load.format;

import com.google.gson.JsonObject;

@FunctionalInterface
public interface FormatUpgrader {
    JsonObject upgrade(JsonObject json);
}
