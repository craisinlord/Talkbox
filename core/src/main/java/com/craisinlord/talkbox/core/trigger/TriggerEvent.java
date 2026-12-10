package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.trigger.TriggerMatcher;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.world.Area;
import java.util.Objects;

public sealed interface TriggerEvent {
    String RECIPE_PREFIX = "recipes/";

    TriggerEventType type();

    boolean matches(Occurrence occurrence);

    default int specificity() {
        return 0;
    }

    record Region(Area area, TbId dimension, boolean leave, PieceRegion piece) implements TriggerEvent {
        public Region {
            if (piece == null) {
                Objects.requireNonNull(area, "area");
            } else {
                area = null;
            }
        }

        public Region(Area area, TbId dimension, boolean leave) {
            this(area, dimension, leave, null);
        }

        public boolean inPiece() {
            return piece != null;
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.REGION;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.RegionEdge edge && edge.enter() != leave;
        }

        @Override
        public int specificity() {
            return (dimension == null ? 1 : 2) + (piece == null ? 0 : 1 + (piece.piece() == null ? 0 : 1) + (piece.area() == null ? 0 : 1));
        }
    }

    record ItemUse(IdMatcher item, Boolean sneaking) implements TriggerEvent {
        public ItemUse {
            Objects.requireNonNull(item, "item");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.ITEM_USE;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.ItemUsed used
                    && item.matches(used.item(), used.tags())
                    && (sneaking == null || sneaking == used.sneaking());
        }

        @Override
        public int specificity() {
            return item.specificity() + (sneaking == null ? 0 : 1);
        }
    }

    record Join(boolean first) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return first ? TriggerEventType.FIRST_JOIN : TriggerEventType.JOIN;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.Joined joined && (!first || joined.first());
        }

        @Override
        public int specificity() {
            return first ? 1 : 0;
        }
    }

    record Advancement(TbId advancement) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.ADVANCEMENT;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.Advancement earned)) {
                return false;
            }
            return advancement == null ? !earned.advancement().path().startsWith(RECIPE_PREFIX) : advancement.equals(earned.advancement());
        }

        @Override
        public int specificity() {
            return advancement == null ? 0 : 1;
        }
    }

    record Quest(TbId quest, QuestState state, String stage, String reason, Boolean repeat) implements TriggerEvent {
        public Quest(TbId quest, QuestState state, String stage) {
            this(quest, state, stage, null, null);
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.QUEST;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.QuestChanged changed)) {
                return false;
            }
            boolean abandoned = Occurrence.QuestChanged.ABANDONED.equals(changed.reason());
            boolean wantsAbandon = Occurrence.QuestChanged.ABANDONED.equals(reason);
            if (abandoned != wantsAbandon) {
                return false;
            }
            return (quest == null || quest.equals(changed.quest()))
                    && (state == null || state == changed.state())
                    && (stage == null || stage.equals(changed.stage()))
                    && (reason == null || reason.equals(changed.reason()))
                    && (repeat == null || repeat == (changed.timesCompleted() > 1));
        }

        @Override
        public int specificity() {
            return (quest == null ? 0 : 1) + (state == null ? 0 : 1) + (stage == null ? 0 : 1) + (reason == null ? 0 : 1)
                    + (repeat == null ? 0 : 1);
        }
    }

    record Death(IdMatcher damage, IdMatcher killer) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.DEATH;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.Died died)) {
                return false;
            }
            if (damage != null && (died.damageType() == null || !damage.matches(died.damageType(), died.damageTags()))) {
                return false;
            }
            return killer == null || died.killerType() != null && killer.matches(died.killerType(), died.killerTags());
        }

        @Override
        public int specificity() {
            return (damage == null ? 0 : damage.specificity()) + (killer == null ? 0 : killer.specificity());
        }
    }

    record Respawn() implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.RESPAWN;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.Respawned;
        }
    }

    record DimensionChange(TbId from, TbId to) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.DIMENSION_CHANGE;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.DimensionChanged changed
                    && (from == null || from.equals(changed.from()))
                    && (to == null || to.equals(changed.to()));
        }

        @Override
        public int specificity() {
            return (from == null ? 0 : 1) + (to == null ? 0 : 1);
        }
    }

    record Sleep(boolean start) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.SLEEP;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.Slept slept)) {
                return false;
            }
            return start ? slept.started() : !slept.started() && slept.morning();
        }
    }

    record Kill(IdMatcher entity) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.KILL;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.Killed killed && (entity == null || entity.matches(killed.entityType(), killed.tags()));
        }

        @Override
        public int specificity() {
            return entity == null ? 0 : entity.specificity();
        }
    }

    record Flag(VariableRef variable, Value to) implements TriggerEvent {
        public Flag {
            Objects.requireNonNull(variable, "variable");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.FLAG;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.FlagChanged changed && variable.equals(changed.variable()) && reaches(changed.now());
        }

        private boolean reaches(Value now) {
            if (to == null) {
                return true;
            }
            Value value = now == null ? Value.ZERO : now;
            if (to instanceof Value.Bool bool) {
                return value.asBoolean() == bool.value();
            }
            if (to instanceof Value.Num num) {
                return value.asNumber() == num.value();
            }
            return value.asString().equals(to.asString());
        }

        @Override
        public int specificity() {
            return to == null ? 1 : 2;
        }
    }

    enum Direction { UP, DOWN, ANY }

    record AffinityTier(TbId npc, String tier, Direction direction) implements TriggerEvent {
        public AffinityTier {
            direction = direction == null ? Direction.ANY : direction;
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.AFFINITY_TIER;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.AffinityTierChanged changed)) {
                return false;
            }
            if (npc != null && !npc.equals(changed.npc())) {
                return false;
            }
            if (tier != null && !tier.equals(changed.newTier())) {
                return false;
            }
            return direction == Direction.ANY || (direction == Direction.UP) == changed.up();
        }

        @Override
        public int specificity() {
            return (npc == null ? 0 : 1) + (tier == null ? 0 : 1) + (direction == Direction.ANY ? 0 : 1);
        }
    }

    record NpcDied(TbId npc, boolean byPlayer) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.NPC_DIED;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.NpcDied died && (npc == null || npc.equals(died.npc())) && (!byPlayer || died.byPlayer());
        }

        @Override
        public int specificity() {
            return (npc == null ? 0 : 1) + (byPlayer ? 1 : 0);
        }
    }

    record NpcRespawned(TbId npc) implements TriggerEvent {
        @Override
        public TriggerEventType type() {
            return TriggerEventType.NPC_RESPAWNED;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.NpcRespawned returned && (npc == null || npc.equals(returned.npc()));
        }

        @Override
        public int specificity() {
            return npc == null ? 0 : 1;
        }
    }

    record Addon(TbId kind, TriggerMatcher matcher) implements TriggerEvent {
        public Addon {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(matcher, "matcher");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.ADDON;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            if (!(occurrence instanceof Occurrence.Addon addon) || !addon.kind().equals(kind)) {
                return false;
            }
            try {
                return matcher.matches(addon.payload());
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.TRIGGER, kind, e);
                return false;
            }
        }

        @Override
        public int specificity() {
            return matcher.specificity();
        }
    }

    record Custom(TbId event) implements TriggerEvent {
        public Custom {
            Objects.requireNonNull(event, "event");
        }

        @Override
        public TriggerEventType type() {
            return TriggerEventType.CUSTOM;
        }

        @Override
        public boolean matches(Occurrence occurrence) {
            return occurrence instanceof Occurrence.Custom custom && event.equals(custom.event());
        }

        @Override
        public int specificity() {
            return 1;
        }
    }
}
