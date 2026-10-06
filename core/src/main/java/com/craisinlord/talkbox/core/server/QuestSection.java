package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.quest.engine.QuestProgress;
import com.craisinlord.talkbox.core.quest.engine.QuestProgressCodec;
import com.craisinlord.talkbox.core.state.store.StateSection;

public final class QuestSection {
    public static final StateSection<QuestProgress> SECTION = StateSection.of(
            QuestProgressCodec.SECTION, QuestProgress::new, QuestProgressCodec::decode, QuestProgressCodec::encode);

    private QuestSection() {}
}
