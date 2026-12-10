package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.PieceLookup;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

public sealed interface QuestEvent {
    QuestEvent POLL = new Poll();
    QuestEvent INVENTORY_CHANGED = new InventoryChanged();

    default Optional<TbId> targetQuest() {
        return Optional.empty();
    }

    record Kill(TbId entityType, Set<TbId> tags) implements QuestEvent {
        public Kill {
            Objects.requireNonNull(entityType, "entityType");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
        }

        public static Kill of(TbId entityType) {
            return new Kill(entityType, Set.of());
        }
    }

    record Craft(TbId item, Set<TbId> tags, int count) implements QuestEvent {
        public Craft {
            Objects.requireNonNull(item, "item");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
            count = Math.max(1, count);
        }

        public static Craft of(TbId item, int count) {
            return new Craft(item, Set.of(), count);
        }
    }

    record Talk(TbId npc) implements QuestEvent {
        public Talk {
            Objects.requireNonNull(npc, "npc");
        }
    }

    record NodeReached(TbId dialogue, String node) implements QuestEvent {
        public NodeReached {
            Objects.requireNonNull(dialogue, "dialogue");
            Objects.requireNonNull(node, "node");
        }
    }

    final class Move implements QuestEvent {
        private final TbId dimension;
        private final double x;
        private final double y;
        private final double z;
        private final TbId biome;
        private final Supplier<Set<TbId>> lookup;
        private final PieceLookup pieces;
        private Set<TbId> structures;

        public Move(TbId dimension, double x, double y, double z, TbId biome, Set<TbId> structures) {
            this(dimension, x, y, z, biome, () -> structures);
        }

        public Move(TbId dimension, double x, double y, double z, TbId biome, Supplier<Set<TbId>> lookup) {
            this(dimension, x, y, z, biome, lookup, PieceLookup.NONE);
        }

        public Move(TbId dimension, double x, double y, double z, TbId biome, Supplier<Set<TbId>> lookup, PieceLookup pieces) {
            this.pieces = pieces == null ? PieceLookup.NONE : pieces;
            this.dimension = Objects.requireNonNull(dimension, "dimension");
            this.x = x;
            this.y = y;
            this.z = z;
            this.biome = biome;
            this.lookup = Objects.requireNonNull(lookup, "lookup");
        }

        public TbId dimension() {
            return dimension;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }

        public TbId biome() {
            return biome;
        }

        public PieceLookup pieces() {
            return pieces;
        }

        public Set<TbId> structures() {
            if (structures == null) {
                Set<TbId> found = lookup.get();
                structures = found == null ? Set.of() : Set.copyOf(found);
            }
            return structures;
        }

        @Override
        public String toString() {
            return "Move[" + dimension + " " + x + " " + y + " " + z + "]";
        }

        public double distanceSquared(double cx, double cy, double cz) {
            double dx = x - cx;
            double dy = y - cy;
            double dz = z - cz;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    record AdvancementEarned(TbId advancement) implements QuestEvent {
        public AdvancementEarned {
            Objects.requireNonNull(advancement, "advancement");
        }
    }

    record BlockInteract(TbId block, Set<TbId> tags, TbId boundNpc) implements QuestEvent {
        public BlockInteract {
            Objects.requireNonNull(block, "block");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
        }
    }

    record HandIn(TbId quest, TbId npc, TbId item, Set<TbId> tags, int count) implements QuestEvent {
        public HandIn {
            Objects.requireNonNull(item, "item");
            tags = tags == null ? Set.of() : Set.copyOf(tags);
            count = Math.max(1, count);
        }

        @Override
        public Optional<TbId> targetQuest() {
            return Optional.ofNullable(quest);
        }
    }

    record InventoryChanged() implements QuestEvent {}

    record Poll() implements QuestEvent {}

    record Custom(TbId quest, TbId key, int amount) implements QuestEvent {
        public Custom {
            Objects.requireNonNull(key, "key");
        }

        @Override
        public Optional<TbId> targetQuest() {
            return Optional.ofNullable(quest);
        }
    }
}
