package com.craisinlord.talkbox.core.sequence.server;

public interface SequenceObserver {
    SequenceObserver NONE = new SequenceObserver() {
        @Override
        public void started(SequencePlayer run) {}

        @Override
        public void ended(SequenceOutcome outcome) {}
    };

    void started(SequencePlayer run);

    void ended(SequenceOutcome outcome);
}
