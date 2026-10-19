package com.craisinlord.talkbox.core.bark.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;

@FunctionalInterface
public interface BarkVoiceSink {
    BarkVoiceSink SILENT = (npc, sound, volume, pitch) -> {};

    void play(NpcHandle npc, TbId sound, float volume, float pitch);
}
