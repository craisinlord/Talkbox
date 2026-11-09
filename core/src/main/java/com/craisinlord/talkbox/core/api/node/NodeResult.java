package com.craisinlord.talkbox.core.api.node;

import java.util.Objects;

public sealed interface NodeResult {
    record Go(String link) implements NodeResult {
        public Go {
            Objects.requireNonNull(link, "link");
        }
    }

    record Wait(int ticks, String link) implements NodeResult {
        public Wait {
            Objects.requireNonNull(link, "link");
            if (ticks < 1) {
                throw new IllegalArgumentException("ticks must be >= 1");
            }
        }
    }

    record AwaitAnswer(int timeoutTicks, String timeoutLink) implements NodeResult {
        public AwaitAnswer {
            if (timeoutTicks < 0) {
                throw new IllegalArgumentException("timeoutTicks must be >= 0");
            }
            if (timeoutTicks > 0 && timeoutLink == null) {
                throw new IllegalArgumentException("a timeout needs a link");
            }
        }
    }

    record End() implements NodeResult {}

    static NodeResult go(String link) {
        return new Go(link);
    }

    static NodeResult waitTicks(int ticks, String link) {
        return new Wait(ticks, link);
    }

    static NodeResult awaitAnswer() {
        return new AwaitAnswer(0, null);
    }

    static NodeResult awaitAnswer(int timeoutTicks, String timeoutLink) {
        return new AwaitAnswer(timeoutTicks, timeoutLink);
    }

    static NodeResult end() {
        return new End();
    }
}
