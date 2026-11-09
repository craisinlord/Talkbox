package com.craisinlord.talkbox.core.api.sequence;

import com.craisinlord.talkbox.core.api.ContentException;

@FunctionalInterface
public interface SequenceStepParser {
    SequenceStep parse(SequenceStepFields fields) throws ContentException;
}
