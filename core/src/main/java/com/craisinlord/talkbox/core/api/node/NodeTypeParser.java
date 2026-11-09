package com.craisinlord.talkbox.core.api.node;

import com.craisinlord.talkbox.core.api.ContentException;

@FunctionalInterface
public interface NodeTypeParser {
    TalkboxNode parse(NodeFields fields) throws ContentException;
}
