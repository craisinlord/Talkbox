package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;

record Frame(TbId dialogue, String node, Target then, ResumePoint resume) {
    Frame(TbId dialogue, Target then) {
        this(dialogue, null, then, null);
    }
}
