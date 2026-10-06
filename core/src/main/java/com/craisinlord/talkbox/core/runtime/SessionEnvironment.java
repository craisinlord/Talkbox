package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.ContentLookup;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.runtime.resume.ResumeStore;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import java.util.UUID;

public interface SessionEnvironment {
    ContentLookup content();

    ActionContext context(ContextRequest request);

    MemoryWriter memory(UUID player);

    long gameTime();

    long nextSeed();

    default ResumeStore resumes(UUID player) {
        return ResumeStore.NONE;
    }

    default RuntimeLimits limits() {
        return RuntimeLimits.DEFAULT;
    }

    default void turn(Runnable body) {
        body.run();
    }

    default void settle() {}
}
