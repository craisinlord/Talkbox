package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.api.TbId;

public interface ResumeAccess {
    ResumeAccess NONE = new ResumeAccess() {
        @Override
        public boolean has(TbId npcOrNull, TbId dialogueOrNull) {
            return false;
        }

        @Override
        public int clear(TbId npcOrNull, TbId dialogueOrNull) {
            return 0;
        }
    };

    boolean has(TbId npcOrNull, TbId dialogueOrNull);

    int clear(TbId npcOrNull, TbId dialogueOrNull);
}
