package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.relationship.load.FactionCategoryLoader;
import com.craisinlord.talkbox.core.relationship.load.RelationshipCategoryLoader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class RelationshipCatalog {
    public static final RelationshipCatalog EMPTY = new RelationshipCatalog(Map.of(), Map.of(), Map.of());

    public record EffectiveNpc(
            TbId npc,
            RelationshipProfile profile,
            double start,
            TierSet tiers,
            GiftRules gifts,
            GiftTable table,
            List<Membership> memberships,
            boolean journal) {
        public double min() {
            return profile.min();
        }

        public double max() {
            return profile.max();
        }

        public double clamp(double value) {
            return profile.clamp(value);
        }

        public Notify notifyMode() {
            return profile.notifyMode();
        }
    }

    public record EffectiveFaction(FactionDefinition definition, RelationshipProfile profile, double start, TierSet tiers) {
        public TbId id() {
            return definition.id();
        }

        public double clamp(double value) {
            return profile.clamp(value);
        }

        public boolean journal() {
            return definition.journal() && profile.journal();
        }
    }

    private final Map<TbId, RelationshipProfile> profiles;
    private final Map<TbId, FactionDefinition> factions;
    private final Map<TbId, NpcRelationship> npcs;
    private final Map<TbId, List<TbId>> members;
    private final boolean profilesLoaded;
    private final boolean factionsLoaded;
    private final Map<TbId, EffectiveNpc> npcCache = new ConcurrentHashMap<>();
    private final Map<TbId, EffectiveFaction> factionCache = new ConcurrentHashMap<>();

    public RelationshipCatalog(Map<TbId, RelationshipProfile> profiles, Map<TbId, FactionDefinition> factions, Map<TbId, NpcRelationship> npcs) {
        this(profiles, factions, npcs, true, true);
    }

    public RelationshipCatalog(Map<TbId, RelationshipProfile> profiles, Map<TbId, FactionDefinition> factions, Map<TbId, NpcRelationship> npcs,
            boolean profilesLoaded, boolean factionsLoaded) {
        this.profilesLoaded = profilesLoaded;
        this.factionsLoaded = factionsLoaded;
        this.profiles = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(profiles, "profiles")));
        this.factions = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(factions, "factions")));
        Map<TbId, NpcRelationship> npcCopy = new LinkedHashMap<>();
        Map<TbId, List<TbId>> byFaction = new LinkedHashMap<>();
        Objects.requireNonNull(npcs, "npcs").forEach((id, relationship) -> {
            NpcRelationship value = relationship == null ? NpcRelationship.NONE : relationship;
            npcCopy.put(id, value);
            for (Membership membership : value.memberships()) {
                byFaction.computeIfAbsent(membership.faction(), key -> new ArrayList<>()).add(id);
            }
        });
        this.npcs = Collections.unmodifiableMap(npcCopy);
        Map<TbId, List<TbId>> frozen = new LinkedHashMap<>();
        byFaction.forEach((faction, list) -> frozen.put(faction, List.copyOf(list)));
        this.members = Collections.unmodifiableMap(frozen);
    }

    public static RelationshipCatalog of(ContentSet content) {
        if (content == null) {
            return EMPTY;
        }
        Map<TbId, NpcRelationship> npcs = new LinkedHashMap<>();
        for (NpcDefinition npc : content.npcs()) {
            npcs.put(npc.id(), npc.relationship());
        }
        return new RelationshipCatalog(RelationshipCategoryLoader.all(content), FactionCategoryLoader.all(content), npcs,
                content.categories().contains(ContentCategories.RELATIONSHIP), content.categories().contains(ContentCategories.FACTION));
    }

    public RelationshipProfile profile(TbId id) {
        RelationshipProfile found = id == null ? null : profiles.get(id);
        if (found != null) {
            return found;
        }
        RelationshipProfile overridden = profiles.get(RelationshipProfile.DEFAULT_ID);
        return overridden != null ? overridden : RelationshipProfile.DEFAULT;
    }

    public boolean profilesLoaded() {
        return profilesLoaded;
    }

    public boolean factionsLoaded() {
        return factionsLoaded;
    }

    public boolean hasProfile(TbId id) {
        return id != null && (RelationshipProfile.DEFAULT_ID.equals(id) || profiles.containsKey(id));
    }

    public Map<TbId, RelationshipProfile> profiles() {
        return profiles;
    }

    public Map<TbId, FactionDefinition> factionDefinitions() {
        return factions;
    }

    public List<TbId> members(TbId faction) {
        return members.getOrDefault(faction, List.of());
    }

    public EffectiveNpc npc(TbId npc) {
        Objects.requireNonNull(npc, "npc");
        return npcCache.computeIfAbsent(npc, this::resolveNpc);
    }

    public Optional<EffectiveFaction> faction(TbId faction) {
        if (faction == null || !factions.containsKey(faction)) {
            return Optional.empty();
        }
        return Optional.of(factionCache.computeIfAbsent(faction, this::resolveFaction));
    }

    public Collection<EffectiveFaction> factions() {
        List<EffectiveFaction> all = new ArrayList<>();
        for (TbId id : factions.keySet()) {
            faction(id).ifPresent(all::add);
        }
        return all;
    }

    public Set<String> allTierIds() {
        Set<String> ids = new LinkedHashSet<>(profile(null).tiers().ids());
        profiles.values().forEach(profile -> ids.addAll(profile.tiers().ids()));
        npcs.values().forEach(relationship -> {
            if (relationship.tiersOverride() != null) {
                ids.addAll(relationship.tiersOverride().ids());
            }
        });
        return ids;
    }

    private EffectiveNpc resolveNpc(TbId id) {
        NpcRelationship relationship = npcs.getOrDefault(id, NpcRelationship.NONE);
        RelationshipProfile profile = profile(relationship.profileOrDefault());
        double start = relationship.startOverride() == null ? profile.start() : profile.clamp(relationship.startOverride());
        TierSet tiers = relationship.tiersOverride() == null ? profile.tiers() : relationship.tiersOverride();
        GiftRules gifts = relationship.giftRulesOverride().apply(profile.gifts());
        boolean journal = profile.journal() && (relationship.journal() == null || relationship.journal());
        return new EffectiveNpc(id, profile, start, tiers, gifts, relationship.gifts(), relationship.memberships(), journal);
    }

    private EffectiveFaction resolveFaction(TbId id) {
        FactionDefinition definition = factions.get(id);
        RelationshipProfile profile = profile(definition.profileOrDefault());
        double start = definition.start() == null ? profile.start() : profile.clamp(definition.start());
        return new EffectiveFaction(definition, profile, start, profile.tiers());
    }
}
