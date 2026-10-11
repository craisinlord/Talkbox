package com.craisinlord.talkbox.core.logic;

import com.craisinlord.talkbox.core.api.TbId;

public sealed interface ActionResult {
    ActionResult DONE = new Done();

    record Done() implements ActionResult {}

    record WaitTicks(int ticks) implements ActionResult {
        public WaitTicks {
            if (ticks < 0) {
                throw new IllegalArgumentException("ticks must be >= 0");
            }
        }
    }

    record AwaitEvent(TbId event, int timeoutTicks) implements ActionResult {}

    record EndConversation() implements ActionResult {}

    static ActionResult done() {
        return DONE;
    }

    static ActionResult waitTicks(int ticks) {
        return new WaitTicks(ticks);
    }
}
