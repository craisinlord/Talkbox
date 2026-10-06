package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;

record LineRequest(int seq, String lineRef, TbId speakerId, String source, String mood, TbId voiceClip,
        boolean seenBefore, String nameOverride) {
    String normalizedMood() {
        return mood == null || mood.isEmpty() ? null : mood;
    }
}
