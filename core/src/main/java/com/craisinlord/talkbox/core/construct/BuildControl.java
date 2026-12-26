package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.WorldEffects;

public interface BuildControl {
    BuildControl NONE = new BuildControl() {
        @Override
        public Outcome start(BuildRequest request) {
            return new Outcome(false, "Buildings cannot be built here");
        }

        @Override
        public int supply(TbId id, TbId village, WorldEffects from) {
            return 0;
        }
    };

    record Outcome(boolean started, String message) {}

    Outcome start(BuildRequest request);

    int supply(TbId id, TbId village, WorldEffects from);
}
