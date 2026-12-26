package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.Membership;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.relationship.TierSet;
import com.craisinlord.talkbox.core.relationship.state.RelationshipState;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class Relationships implements RelationshipView, RelationshipControl {
    private static final double EPSILON = 1e-9;

    private final RelationshipCatalog catalog;
    private final Supplier<RelationshipState> values;
    private final Supplier<RelationshipState> gifts;
    private final Runnable dirty;
    private final LongSupplier clock;
    private final LongSupplier day;
    private final ChangeSink sink;

    public Relationships(RelationshipCatalog catalog, Supplier<RelationshipState> values, Supplier<RelationshipState> gifts, Runnable dirty,
            LongSupplier clock, LongSupplier day, ChangeSink sink) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.values = Objects.requireNonNull(values, "values");
        this.gifts = Objects.requireNonNull(gifts, "gifts");
        this.dirty = dirty == null ? () -> {} : dirty;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.day = Objects.requireNonNull(day, "day");
        this.sink = sink == null ? ChangeSink.NONE : sink;
    }

    public RelationshipCatalog catalog() {
        return catalog;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public double affinity(TbId npc) {
        if (npc == null) {
            return 0;
        }
        RelationshipCatalog.EffectiveNpc effective = catalog.npc(npc);
        return effective.clamp(values.get().affinity(npc).orElse(effective.start()));
    }

    @Override
    public TierSet tiers(TbId npc) {
        return npc == null ? TierSet.EMPTY : catalog.npc(npc).tiers();
    }

    @Override
    public double reputation(TbId faction) {
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog.faction(faction);
        if (effective.isEmpty()) {
            return 0;
        }
        return effective.get().clamp(values.get().reputation(faction).orElse(effective.get().start()));
    }

    @Override
    public TierSet reputationTiers(TbId faction) {
        return catalog.faction(faction).map(RelationshipCatalog.EffectiveFaction::tiers).orElse(TierSet.EMPTY);
    }

    @Override
    public boolean giftedToday(TbId npc) {
        return npc != null && GiftService.giftedOn(gifts.get().npc(npc), day.getAsLong());
    }

    public boolean isTouched(TbId npc) {
        return npc != null && values.get().affinity(npc).isPresent();
    }

    public boolean isFactionTouched(TbId faction) {
        return faction != null && values.get().reputation(faction).isPresent();
    }

    @Override
    public boolean addAffinity(TbId npc, double amount, boolean spill, Notify notify) {
        if (npc == null || !Double.isFinite(amount)) {
            return false;
        }
        boolean changed = applyAffinity(npc, affinity(npc) + amount, notify);
        if (spill && amount != 0) {
            for (Membership membership : catalog.npc(npc).memberships()) {
                Optional<RelationshipCatalog.EffectiveFaction> faction = catalog.faction(membership.faction());
                if (faction.isPresent()) {
                    double delta = amount * faction.get().definition().spill() * membership.weight();
                    if (Math.abs(delta) > EPSILON) {
                        addReputation(membership.faction(), delta, true);
                    }
                }
            }
        }
        return changed;
    }

    @Override
    public boolean setAffinity(TbId npc, double value) {
        return npc != null && Double.isFinite(value) && applyAffinity(npc, value, null);
    }

    @Override
    public boolean resetAffinity(TbId npc) {
        if (npc == null) {
            return false;
        }
        double old = affinity(npc);
        Tier oldTier = tier(npc).orElse(null);
        if (!values.get().clearAffinity(npc)) {
            return false;
        }
        dirty.run();
        double now = affinity(npc);
        Tier newTier = tier(npc).orElse(null);
        sink.affinityChanged(npc, old, now, oldTier, newTier, Notify.NONE);
        return true;
    }

    @Override
    public boolean addReputation(TbId faction, double amount, boolean spill) {
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog.faction(faction);
        if (effective.isEmpty() || !Double.isFinite(amount)) {
            return false;
        }
        boolean changed = applyReputation(effective.get(), reputation(faction) + amount);
        if (spill && amount != 0) {
            for (Map.Entry<TbId, Double> relation : effective.get().definition().relations().entrySet()) {
                if (relation.getKey().equals(faction)) {
                    continue;
                }
                Optional<RelationshipCatalog.EffectiveFaction> other = catalog.faction(relation.getKey());
                double delta = amount * relation.getValue();
                if (other.isPresent() && Math.abs(delta) > EPSILON) {
                    applyReputation(other.get(), reputation(relation.getKey()) + delta);
                }
            }
        }
        return changed;
    }

    @Override
    public boolean setReputation(TbId faction, double value) {
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog.faction(faction);
        return effective.isPresent() && Double.isFinite(value) && applyReputation(effective.get(), value);
    }

    public boolean resetReputation(TbId faction) {
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog.faction(faction);
        if (faction == null) {
            return false;
        }
        double old = reputation(faction);
        Tier oldTier = reputationTier(faction).orElse(null);
        if (!values.get().removeFaction(faction)) {
            return false;
        }
        dirty.run();
        if (effective.isPresent()) {
            sink.reputationChanged(faction, old, reputation(faction), oldTier, reputationTier(faction).orElse(null), Notify.NONE);
        }
        return true;
    }

    @Override
    public GiftOutcome giveGift(TbId npc, int count, WorldView world, WorldEffects effects) {
        if (npc == null) {
            return GiftOutcome.UNAVAILABLE;
        }
        GiftOutcome outcome = GiftService.give(catalog.npc(npc), gifts.get(), count, world, effects, day.getAsLong());
        if (outcome.given()) {
            dirty.run();
            addAffinity(npc, outcome.amount(), true, null);
            sink.giftGiven(npc, outcome.item(), outcome.category(), outcome.amount());
        }
        return outcome;
    }

    private boolean applyAffinity(TbId npc, double target, Notify notify) {
        RelationshipCatalog.EffectiveNpc effective = catalog.npc(npc);
        double old = affinity(npc);
        double now = effective.clamp(target);
        Tier oldTier = effective.tiers().tierFor(old).orElse(null);
        values.get().setAffinity(npc, now, clock.getAsLong());
        dirty.run();
        if (Math.abs(now - old) <= EPSILON) {
            return false;
        }
        Tier newTier = effective.tiers().tierFor(now).orElse(null);
        sink.affinityChanged(npc, old, now, oldTier, newTier, notify == null ? effective.notifyMode() : notify);
        return true;
    }

    private boolean applyReputation(RelationshipCatalog.EffectiveFaction faction, double target) {
        double old = reputation(faction.id());
        double now = faction.clamp(target);
        Tier oldTier = faction.tiers().tierFor(old).orElse(null);
        values.get().setReputation(faction.id(), now, clock.getAsLong());
        dirty.run();
        if (Math.abs(now - old) <= EPSILON) {
            return false;
        }
        sink.reputationChanged(faction.id(), old, now, oldTier, faction.tiers().tierFor(now).orElse(null), faction.profile().notifyMode());
        return true;
    }
}
