package com.craisinlord.talkbox.core.runtime.effect;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public sealed interface ConversationEffect {
    long seq();

    record ShowLine(long seq, String contentRef, TbId speaker, TextSource text, String mood, TbId voiceClip, boolean seen)
            implements ConversationEffect {
        public ShowLine {
            Objects.requireNonNull(contentRef, "contentRef");
            Objects.requireNonNull(speaker, "speaker");
            Objects.requireNonNull(text, "text");
        }
    }

    record ShowChoices(long seq, String node, TextSource prompt, TbId speaker, List<PresentedChoice> choices, int timeoutTicks)
            implements ConversationEffect {
        public ShowChoices {
            Objects.requireNonNull(node, "node");
            Objects.requireNonNull(speaker, "speaker");
            prompt = prompt == null ? TextSource.EMPTY : prompt;
            choices = List.copyOf(choices);
            timeoutTicks = Math.max(0, timeoutTicks);
        }

        public Optional<PresentedChoice> choice(String key) {
            return choices.stream().filter(c -> c.key().equals(key)).findFirst();
        }
    }

    record RequestHandIn(long seq, TextSource prompt, TbId speaker, List<ItemTake> items) implements ConversationEffect {
        public RequestHandIn {
            Objects.requireNonNull(speaker, "speaker");
            items = List.copyOf(Objects.requireNonNull(items, "items"));
            prompt = prompt == null ? TextSource.EMPTY : prompt;
        }
    }

    record RequestInput(long seq, TextSource prompt, TbId speaker, int maxLength) implements ConversationEffect {
        public RequestInput {
            Objects.requireNonNull(speaker, "speaker");
            prompt = prompt == null ? TextSource.EMPTY : prompt;
        }
    }

    record OpenTrade(long seq, TbId trade) implements ConversationEffect {
        public OpenTrade {
            Objects.requireNonNull(trade, "trade");
        }
    }

    record StartSequence(long seq, TbId sequence) implements ConversationEffect {
        public StartSequence {
            Objects.requireNonNull(sequence, "sequence");
        }
    }

    record Wait(long seq, int ticks, TbId event) implements ConversationEffect {
        public Optional<TbId> awaitedEvent() {
            return Optional.ofNullable(event);
        }
    }

    record Animate(long seq, TbId speaker, Kind kind, String name, int ticks) implements ConversationEffect {
        public enum Kind { GESTURE, EMOTE }

        public Animate {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(name, "name");
        }
    }

    record End(long seq, EndReason reason, String detail) implements ConversationEffect {
        public End {
            Objects.requireNonNull(reason, "reason");
            detail = detail == null ? "" : detail;
        }
    }
}
