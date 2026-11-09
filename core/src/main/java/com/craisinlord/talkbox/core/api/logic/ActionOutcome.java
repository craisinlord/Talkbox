package com.craisinlord.talkbox.core.api.logic;

public sealed interface ActionOutcome {
    record Done() implements ActionOutcome {}

    record Wait(int ticks) implements ActionOutcome {
        public Wait {
            if (ticks < 0) {
                throw new IllegalArgumentException("ticks must be >= 0");
            }
        }
    }

    record EndConversation() implements ActionOutcome {}

    static ActionOutcome done() {
        return new Done();
    }

    static ActionOutcome waitTicks(int ticks) {
        return new Wait(ticks);
    }

    static ActionOutcome endConversation() {
        return new EndConversation();
    }
}
