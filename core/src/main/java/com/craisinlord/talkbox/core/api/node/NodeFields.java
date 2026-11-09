package com.craisinlord.talkbox.core.api.node;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonObject;

public interface NodeFields {
    JsonObject json();

    ParseContext context();

    void requireLink(String field) throws ContentException;

    boolean optionalLink(String field) throws ContentException;
}
