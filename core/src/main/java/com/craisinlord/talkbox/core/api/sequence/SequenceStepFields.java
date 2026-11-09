package com.craisinlord.talkbox.core.api.sequence;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonObject;

public interface SequenceStepFields {
    JsonObject json();

    ParseContext context();

    void requireParticipant(String field) throws ContentException;

    boolean optionalParticipant(String field) throws ContentException;

    void requirePosition(String field) throws ContentException;

    boolean optionalPosition(String field) throws ContentException;
}
