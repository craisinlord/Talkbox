package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.logic.builtin.WeatherCondition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public sealed interface BarkTrigger {
    UUID player();

    NpcHandle npc();

    BarkTriggerType type();

    default boolean targetsNearby() {
        return npc() == null;
    }

    default boolean accepts(NpcHandle handle) {
        return true;
    }

    record Proximity(NpcHandle npc, UUID player, boolean entered, double radius) implements BarkTrigger {
        public Proximity {
            Objects.requireNonNull(npc, "npc");
            Objects.requireNonNull(player, "player");
        }

        public static Proximity entered(NpcHandle npc, UUID player) {
            return new Proximity(npc, player, true, Double.NaN);
        }

        public static Proximity left(NpcHandle npc, UUID player) {
            return new Proximity(npc, player, false, Double.NaN);
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.PROXIMITY;
        }
    }

    record Idle(NpcHandle npc, UUID player) implements BarkTrigger {
        public Idle {
            Objects.requireNonNull(npc, "npc");
            Objects.requireNonNull(player, "player");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.IDLE;
        }
    }

    record Hit(NpcHandle npc, UUID player) implements BarkTrigger {
        public Hit {
            Objects.requireNonNull(npc, "npc");
            Objects.requireNonNull(player, "player");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.HIT;
        }
    }

    record ItemNearby(NpcHandle npc, UUID player, TbId item, Set<TbId> tags, boolean dropped) implements BarkTrigger {
        public ItemNearby {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(item, "item");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
        }

        public ItemNearby at(NpcHandle handle) {
            return new ItemNearby(handle, player, item, tags, dropped);
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.ITEM;
        }
    }

    record TimePhase(UUID player, NpcHandle npc, TimeCondition.Period phase) implements BarkTrigger {
        public TimePhase {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(phase, "phase");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.TIME;
        }
    }

    record Weather(UUID player, NpcHandle npc, WeatherCondition.Weather weather) implements BarkTrigger {
        public Weather {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(weather, "weather");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.WEATHER;
        }
    }

    record QuestChanged(UUID player, TbId quest, QuestState state, String stage, Set<TbId> involvedNpcs) implements BarkTrigger {
        public QuestChanged {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(quest, "quest");
            Objects.requireNonNull(state, "state");
            involvedNpcs = involvedNpcs == null ? Set.of() : Set.copyOf(involvedNpcs);
        }

        public static Optional<QuestChanged> of(UUID player, QuestChange change, Set<TbId> involvedNpcs) {
            if (change instanceof QuestChange.Started started) {
                return Optional.of(new QuestChanged(player, change.quest(), QuestState.ACTIVE, started.stage(), involvedNpcs));
            }
            if (change instanceof QuestChange.StageChanged stage) {
                return Optional.of(new QuestChanged(player, change.quest(), QuestState.ACTIVE, stage.to(), involvedNpcs));
            }
            if (change instanceof QuestChange.Completed) {
                return Optional.of(new QuestChanged(player, change.quest(), QuestState.COMPLETED, null, involvedNpcs));
            }
            if (change instanceof QuestChange.TurnedIn) {
                return Optional.of(new QuestChanged(player, change.quest(), QuestState.TURNED_IN, null, involvedNpcs));
            }
            if (change instanceof QuestChange.Failed) {
                return Optional.of(new QuestChanged(player, change.quest(), QuestState.FAILED, null, involvedNpcs));
            }
            return Optional.empty();
        }

        @Override
        public NpcHandle npc() {
            return null;
        }

        @Override
        public boolean accepts(NpcHandle handle) {
            return involvedNpcs.isEmpty() || involvedNpcs.contains(handle.npc());
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.QUEST;
        }
    }

    record DialogueEnded(NpcHandle npc, UUID player, TbId dialogue, String outcome) implements BarkTrigger {
        public DialogueEnded {
            Objects.requireNonNull(npc, "npc");
            Objects.requireNonNull(player, "player");
            outcome = outcome == null ? "" : outcome.trim().toLowerCase(Locale.ROOT);
        }

        public static DialogueEnded of(NpcHandle npc, UUID player, TbId dialogue, EndReason reason) {
            return new DialogueEnded(npc, player, dialogue, reason == null ? "" : reason.name());
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.DIALOGUE_END;
        }
    }

    record Addon(UUID player, TbId wantedNpc, TbId kind, Object payload) implements BarkTrigger {
        public Addon {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public NpcHandle npc() {
            return null;
        }

        @Override
        public boolean accepts(NpcHandle handle) {
            return wantedNpc == null || wantedNpc.equals(handle.npc());
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.ADDON;
        }
    }

    record Custom(UUID player, NpcHandle npc, TbId event) implements BarkTrigger {
        public Custom {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(event, "event");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.CUSTOM;
        }
    }
}
