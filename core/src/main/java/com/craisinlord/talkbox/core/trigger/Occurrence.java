package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import java.util.Objects;
import java.util.Set;

public sealed interface Occurrence {
    TriggerEventType type();

    record RegionEdge(String region, boolean enter) implements Occurrence {
        public RegionEdge {
            Objects.requireNonNull(region, "region");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.REGION;
        }
    }

    record ItemUsed(TbId item, Set<TbId> tags, boolean sneaking) implements Occurrence {
        public ItemUsed {
            Objects.requireNonNull(item, "item");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.ITEM_USE;
        }
    }

    record Joined(boolean first) implements Occurrence {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.JOIN;
        }
    }

    record Advancement(TbId advancement) implements Occurrence {
        public Advancement {
            Objects.requireNonNull(advancement, "advancement");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.ADVANCEMENT;
        }
    }

    record QuestChanged(TbId quest, QuestState state, String stage, String reason, int timesCompleted) implements Occurrence {
        public static final String ABANDONED = "abandoned";

        public QuestChanged {
            Objects.requireNonNull(quest, "quest");
            Objects.requireNonNull(state, "state");
        }

        public QuestChanged(TbId quest, QuestState state, String stage) {
            this(quest, state, stage, null, 0);
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.QUEST;
        }
    }

    record Died(TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) implements Occurrence {
        public Died {
            damageTags = damageTags == null ? Set.of() : Set.copyOf(damageTags);
            killerTags = killerTags == null ? Set.of() : Set.copyOf(killerTags);
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.DEATH;
        }
    }

    record Respawned() implements Occurrence {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.RESPAWN;
        }
    }

    record DimensionChanged(TbId from, TbId to) implements Occurrence {
        public DimensionChanged {
            Objects.requireNonNull(to, "to");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.DIMENSION_CHANGE;
        }
    }

    record Slept(boolean started, boolean morning) implements Occurrence {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.SLEEP;
        }
    }

    record Killed(TbId entityType, Set<TbId> tags) implements Occurrence {
        public Killed {
            Objects.requireNonNull(entityType, "entityType");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.KILL;
        }
    }

    record FlagChanged(VariableRef variable, Value old, Value now) implements Occurrence {
        public FlagChanged {
            Objects.requireNonNull(variable, "variable");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.FLAG;
        }
    }

    record AffinityTierChanged(TbId npc, String oldTier, String newTier, boolean up) implements Occurrence {
        public AffinityTierChanged {
            Objects.requireNonNull(npc, "npc");
            Objects.requireNonNull(newTier, "newTier");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.AFFINITY_TIER;
        }
    }

    record NpcDied(TbId npc, boolean byPlayer) implements Occurrence {
        public NpcDied {
            Objects.requireNonNull(npc, "npc");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.NPC_DIED;
        }
    }

    record NpcRespawned(TbId npc) implements Occurrence {
        public NpcRespawned {
            Objects.requireNonNull(npc, "npc");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.NPC_RESPAWNED;
        }
    }

    record Addon(TbId kind, Object payload) implements Occurrence {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.ADDON;
        }
    }

    record Custom(TbId event) implements Occurrence {
        public Custom {
            Objects.requireNonNull(event, "event");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.CUSTOM;
        }
    }
}
