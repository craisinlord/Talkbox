package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.net.message.RelationshipSyncMessage;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.relationship.Membership;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.relationship.TierSet;
import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import com.craisinlord.talkbox.core.relationship.server.ChangeSink;
import com.craisinlord.talkbox.core.relationship.server.RelationshipText;
import com.craisinlord.talkbox.core.relationship.server.Relationships;
import com.craisinlord.talkbox.core.relationship.state.RelationshipSection;
import com.craisinlord.talkbox.core.relationship.state.RelationshipState;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

final class RelationshipBridge implements ServerService {
    static final String FEATURE = "relationships";
    static final List<String> ACTIONS = List.of("set", "add", "reset");
    private static final String NPC_KEY = "n|";
    private static final String FACTION_KEY = "f|";
    private static final double EPSILON = 1e-9;
    private static final long TICKS_PER_DAY = 24_000L;
    private static final long SEED_SALT = 0x5DEECE66DL;

    private final TalkboxServer server;
    private final SplittableRandom random;
    private final Map<UUID, Set<String>> dirty = new HashMap<>();
    private final Map<UUID, List<RelationshipSync.Toast>> toasts = new HashMap<>();
    private final Set<UUID> fullSync = new LinkedHashSet<>();

    RelationshipBridge(TalkboxServer server) {
        this.server = server;
        this.random = new SplittableRandom(server.options().clockMillis().getAsLong() ^ SEED_SALT);
    }

    @Override
    public String serviceName() {
        return "relationships";
    }

    boolean enabled() {
        return server.config().features().isEnabled(FEATURE);
    }

    RelationshipCatalog catalog() {
        return server.content().relationships();
    }

    Relationships forPlayer(OnlinePlayer player) {
        if (!enabled() || player == null) {
            return null;
        }
        UUID id = player.id();
        return new Relationships(catalog(), () -> server.teams().relationshipValues(player),
                () -> player.state().sections().get(RelationshipSection.SECTION), () -> server.teams().relationshipsChanged(player),
                () -> server.platform().gameTime(), () -> day(id), new Sink(id));
    }

    void talked(UUID player, TbId npc) {
        if (enabled() && player != null && npc != null) {
            markNpc(player, npc);
        }
    }

    @Override
    public void contentReloaded(ContentSet content) {
        fullSync.addAll(server.readyPlayers());
    }

    void resync(UUID player) {
        if (enabled() && player != null && server.isReady(player)) {
            fullSync.remove(player);
            dirty.remove(player);
            sendFull(player);
        }
    }

    @Override
    public void playerLeft(UUID player) {
        dirty.remove(player);
        toasts.remove(player);
        fullSync.remove(player);
    }

    @Override
    public void stop() {
        dirty.clear();
        toasts.clear();
        fullSync.clear();
    }

    void flush() {
        if (!enabled()) {
            stop();
            return;
        }
        for (UUID player : new ArrayList<>(fullSync)) {
            if (server.isReady(player)) {
                dirty.remove(player);
                sendFull(player);
            }
        }
        fullSync.clear();
        if (dirty.isEmpty() && toasts.isEmpty()) {
            return;
        }
        Set<UUID> players = new LinkedHashSet<>(dirty.keySet());
        players.addAll(toasts.keySet());
        for (UUID player : players) {
            Set<String> keys = dirty.remove(player);
            List<RelationshipSync.Toast> pending = toasts.remove(player);
            Optional<OnlinePlayer> online = server.online(player);
            if (online.isEmpty() || !server.isReady(player)) {
                continue;
            }
            server.npcViews().markDirty(player);
            List<RelationshipSync.Entry> entries = new ArrayList<>();
            if (keys != null) {
                Relationships relationships = forPlayer(online.get());
                for (String key : keys) {
                    entries.add(entry(online.get(), relationships, key));
                }
            }
            send(player, false, entries, pending == null ? List.of() : pending);
        }
    }

    void resetNpc(UUID player, TbId npc) {
        server.storage().editPlayer(player, state -> {
            if (state.sections().get(RelationshipSection.SECTION).removeNpc(npc)) {
                state.markDirty();
            }
        });
        server.online(player).map(this::forPlayer).ifPresent(relationships -> relationships.resetAffinity(npc));
        if (server.online(player).isPresent()) {
            markNpc(player, npc);
        }
    }

    Optional<Double> affinity(UUID player, TbId npc) {
        return relationships(player).map(r -> r.affinity(npc));
    }

    boolean addAffinity(UUID player, TbId npc, double amount) {
        return npc != null && relationships(player).map(r -> r.addAffinity(npc, amount, true, null)).orElse(false);
    }

    Optional<Double> reputation(UUID player, TbId faction) {
        return relationships(player).filter(r -> catalog().faction(faction).isPresent()).map(r -> r.reputation(faction));
    }

    boolean addReputation(UUID player, TbId faction, double amount) {
        return relationships(player).map(r -> r.addReputation(faction, amount, true)).orElse(false);
    }

    List<String> relationshipCommand(UUID player, TbId npc, String action, Double amount) {
        if (!enabled()) {
            return List.of("Relationships are turned off (feature toggle " + FEATURE + ")");
        }
        String name = server.playerName(player);
        Optional<OnlinePlayer> online = server.online(player);
        if (online.isEmpty()) {
            return List.of("No loaded Talkbox state for " + name);
        }
        Relationships relationships = forPlayer(online.get());
        RelationshipState state = online.get().state().sections().get(RelationshipSection.SECTION);
        if (action == null) {
            return npc == null ? listNpcs(online.get(), relationships, server.teams().relationshipValues(online.get()), name) : describeNpc(relationships, state, npc, name, day(player));
        }
        switch (action) {
            case "set":
            case "add":
                if (npc == null || amount == null || !Double.isFinite(amount)) {
                    return List.of("Name an NPC and an amount");
                }
                if ("set".equals(action)) {
                    relationships.setAffinity(npc, amount);
                } else {
                    relationships.addAffinity(npc, amount, true, null);
                }
                markNpc(player, npc);
                return describeNpc(relationships, state, npc, name, day(player));
            case "reset":
                if (npc == null) {
                    RelationshipState values = server.teams().relationshipValues(online.get());
                    int removed = values.clearNpcs();
                    state.clearNpcs();
                    server.teams().relationshipsChanged(online.get());
                    fullSync.addAll(server.teams().sharingRelationships(player));
                    return List.of("Reset affinity with " + removed + " NPC(s) for " + name);
                }
                relationships.resetAffinity(npc);
                state.removeNpc(npc);
                online.get().state().markDirty();
                markNpc(player, npc);
                return List.of("Reset affinity with " + npc + " for " + name + " (now " + RelationshipText.number(relationships.affinity(npc)) + ")");
            default:
                return List.of("Unknown relationship action '" + action + "'; expected " + String.join(", ", ACTIONS));
        }
    }

    List<String> reputationCommand(UUID player, TbId faction, String action, Double amount) {
        if (!enabled()) {
            return List.of("Relationships are turned off (feature toggle " + FEATURE + ")");
        }
        String name = server.playerName(player);
        Optional<OnlinePlayer> online = server.online(player);
        if (online.isEmpty()) {
            return List.of("No loaded Talkbox state for " + name);
        }
        Relationships relationships = forPlayer(online.get());
        if (faction == null) {
            List<String> lines = new ArrayList<>();
            lines.add(name + ": " + catalog().factionDefinitions().size() + " faction(s)");
            for (RelationshipCatalog.EffectiveFaction effective : catalog().factions()) {
                lines.add("  " + describeFaction(relationships, effective.id()));
            }
            return lines;
        }
        if (catalog().faction(faction).isEmpty()) {
            return List.of("Unknown faction " + faction);
        }
        if (action == null) {
            return List.of(name + " / " + describeFaction(relationships, faction));
        }
        switch (action) {
            case "set":
            case "add":
                if (amount == null || !Double.isFinite(amount)) {
                    return List.of("Name an amount");
                }
                if ("set".equals(action)) {
                    relationships.setReputation(faction, amount);
                } else {
                    relationships.addReputation(faction, amount, true);
                }
                return List.of(name + " / " + describeFaction(relationships, faction));
            case "reset":
                relationships.resetReputation(faction);
                markFaction(player, faction);
                return List.of("Reset reputation with " + faction + " for " + name + " (now "
                        + RelationshipText.number(relationships.reputation(faction)) + ")");
            default:
                return List.of("Unknown reputation action '" + action + "'; expected " + String.join(", ", ACTIONS));
        }
    }

    List<String> factionSuggestions() {
        List<String> ids = new ArrayList<>();
        catalog().factionDefinitions().keySet().stream().sorted().forEach(id -> ids.add(id.toString()));
        return ids;
    }

    private List<String> listNpcs(OnlinePlayer player, Relationships relationships, RelationshipState state, String name) {
        Set<TbId> npcs = new LinkedHashSet<>();
        for (NpcDefinition npc : server.content().content().npcs()) {
            if (relationships.isTouched(npc.id()) || talked(player, npc.id())) {
                npcs.add(npc.id());
            }
        }
        state.npcs().keySet().forEach(key -> {
            TbId id = TbId.tryParse(key, TbId.DEFAULT_NAMESPACE);
            if (id != null && relationships.isTouched(id)) {
                npcs.add(id);
            }
        });
        List<String> lines = new ArrayList<>();
        lines.add(name + ": affinity with " + npcs.size() + " NPC(s)");
        npcs.stream().sorted().forEach(npc -> lines.add("  " + npc + " " + RelationshipText.number(relationships.affinity(npc)) + " ("
                + relationships.tier(npc).map(Tier::plainName).orElse("no tier") + ")"
                + (server.content().content().npc(npc).isEmpty() ? " [unknown NPC]" : "")));
        return lines;
    }

    private List<String> describeNpc(Relationships relationships, RelationshipState state, TbId npc, String name, long today) {
        RelationshipCatalog.EffectiveNpc effective = catalog().npc(npc);
        double value = relationships.affinity(npc);
        Optional<Tier> tier = relationships.tier(npc);
        Optional<Tier> next = effective.tiers().next(tier.orElse(null));
        RelationshipState.NpcEntry entry = state.npc(npc);
        List<String> lines = new ArrayList<>();
        lines.add(name + " / " + npc + ": affinity " + RelationshipText.number(value) + " (" + tier.map(Tier::plainName).orElse("no tier") + ")"
                + (relationships.isTouched(npc) ? "" : " [untouched, start " + RelationshipText.number(effective.start()) + "]"));
        lines.add("  profile " + effective.profile().id() + ", range " + RelationshipText.number(effective.min()) + ".."
                + RelationshipText.number(effective.max()) + next.map(t -> ", next " + t.plainName() + " at " + RelationshipText.number(t.from())).orElse(""));
        lines.add("  gifts today " + entry.giftsOn(today) + "/" + limit(effective.gifts().perDay()) + ", this week "
                + entry.giftsInWeek(RelationshipState.weekOf(today)) + "/" + limit(effective.gifts().perWeek())
                + (entry.lastGift() == null ? "" : ", last " + entry.lastGift()));
        return lines;
    }

    private String describeFaction(Relationships relationships, TbId faction) {
        Optional<Tier> tier = relationships.reputationTier(faction);
        return faction + ": reputation " + RelationshipText.number(relationships.reputation(faction)) + " ("
                + tier.map(Tier::plainName).orElse("no tier") + ")" + (relationships.isFactionTouched(faction) ? "" : " [untouched]");
    }

    private static String limit(int value) {
        return value <= 0 ? "unlimited" : Integer.toString(value);
    }

    private Optional<Relationships> relationships(UUID player) {
        return server.online(player).map(this::forPlayer);
    }

    private void sendFull(UUID player) {
        Optional<OnlinePlayer> online = server.online(player);
        if (online.isEmpty()) {
            return;
        }
        Relationships relationships = forPlayer(online.get());
        List<RelationshipSync.Entry> entries = new ArrayList<>();
        for (NpcDefinition npc : server.content().content().npcs()) {
            RelationshipSync.Entry entry = npcEntry(online.get(), relationships, npc.id());
            if (!entry.removed()) {
                entries.add(entry);
            }
        }
        for (RelationshipCatalog.EffectiveFaction faction : catalog().factions()) {
            RelationshipSync.Entry entry = factionEntry(online.get(), relationships, faction.id());
            if (!entry.removed()) {
                entries.add(entry);
            }
        }
        List<RelationshipSync.Toast> pending = toasts.remove(player);
        send(player, true, entries, pending == null ? List.of() : pending);
    }

    private void send(UUID player, boolean replaceAll, List<RelationshipSync.Entry> entries, List<RelationshipSync.Toast> pending) {
        if (!replaceAll && entries.isEmpty() && pending.isEmpty()) {
            return;
        }
        for (RelationshipSync sync : RelationshipSync.chunks(replaceAll, entries, pending)) {
            server.outbound().send(player, new RelationshipSyncMessage(sync));
        }
    }

    private RelationshipSync.Entry entry(OnlinePlayer player, Relationships relationships, String key) {
        TbId id = TbId.tryParse(key.substring(2), TbId.DEFAULT_NAMESPACE);
        boolean npc = key.startsWith(NPC_KEY);
        if (id == null) {
            return RelationshipSync.Entry.removed(npc ? RelationshipSync.Kind.NPC : RelationshipSync.Kind.FACTION, TbId.talkbox("invalid"));
        }
        return npc ? npcEntry(player, relationships, id) : factionEntry(player, relationships, id);
    }

    private RelationshipSync.Entry npcEntry(OnlinePlayer player, Relationships relationships, TbId npc) {
        Optional<NpcDefinition> definition = server.content().content().npc(npc);
        RelationshipCatalog.EffectiveNpc effective = catalog().npc(npc);
        if (definition.isEmpty() || !effective.journal() || !listed(player, relationships, npc, effective)) {
            return RelationshipSync.Entry.removed(RelationshipSync.Kind.NPC, npc);
        }
        NpcPresentation presentation = NpcPresentation.of(definition.get(),
                server.context(player.id(), npc, null, new HashMap<>(), new SplittableRandom(random.nextLong())));
        if (!presentation.visible()) {
            return RelationshipSync.Entry.removed(RelationshipSync.Kind.NPC, npc);
        }
        return build(RelationshipSync.Kind.NPC, npc, presentation.localizedName(),
                presentation.title() == null ? Localized.EMPTY : presentation.title().localized(), effective.tiers(),
                relationships.affinity(npc), effective.min(), effective.max(), relationships.giftedToday(npc));
    }

    private RelationshipSync.Entry factionEntry(OnlinePlayer player, Relationships relationships, TbId faction) {
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog().faction(faction);
        if (effective.isEmpty() || !effective.get().journal()) {
            return RelationshipSync.Entry.removed(RelationshipSync.Kind.FACTION, faction);
        }
        boolean listed = relationships.isFactionTouched(faction);
        if (!listed) {
            for (TbId member : catalog().members(faction)) {
                RelationshipCatalog.EffectiveNpc npc = catalog().npc(member);
                if (npc.journal() && listed(player, relationships, member, npc)) {
                    listed = true;
                    break;
                }
            }
        }
        if (!listed) {
            return RelationshipSync.Entry.removed(RelationshipSync.Kind.FACTION, faction);
        }
        return build(RelationshipSync.Kind.FACTION, faction, localized(effective.get().definition().name()),
                localized(effective.get().definition().description()), effective.get().tiers(), relationships.reputation(faction),
                effective.get().profile().min(), effective.get().profile().max(), false);
    }

    private static RelationshipSync.Entry build(RelationshipSync.Kind kind, TbId id, Localized name, Localized title, TierSet tiers, double value,
            double min, double max, boolean gifted) {
        Optional<Tier> tier = tiers.tierFor(value);
        Optional<Tier> next = tiers.next(tier.orElse(null));
        List<Double> ticks = new ArrayList<>();
        tiers.tiers().forEach(t -> ticks.add(t.from()));
        return new RelationshipSync.Entry(kind, id, false, name.text(), title.text(), tier.map(Tier::id).orElse(""), tier.map(Tier::plainName).orElse(""),
                tier.map(t -> tiers.rank(t.id())).orElse(-1), tiers.size(), value, min, max, tier.map(Tier::from).orElse(min),
                next.map(Tier::from).orElse(null), gifted, ticks, name.key(), title.key(), tier.map(t -> t.localizedName().key()).orElse(null));
    }

    private static Localized localized(TextSource source) {
        return source == null ? Localized.EMPTY : source.localized();
    }

    private boolean listed(OnlinePlayer player, Relationships relationships, TbId npc, RelationshipCatalog.EffectiveNpc effective) {
        return talked(player, npc) || Math.abs(relationships.affinity(npc) - effective.start()) > EPSILON;
    }

    private static boolean talked(OnlinePlayer player, TbId npc) {
        return player.state().findNpc(npc).map(memory -> memory.timesTalked() > 0).orElse(false);
    }

    private void markNpc(UUID player, TbId npc) {
        Set<String> keys = dirty.computeIfAbsent(player, key -> new LinkedHashSet<>());
        keys.add(NPC_KEY + npc);
        for (Membership membership : catalog().npc(npc).memberships()) {
            keys.add(FACTION_KEY + membership.faction());
        }
    }

    private void markFaction(UUID player, TbId faction) {
        dirty.computeIfAbsent(player, key -> new LinkedHashSet<>()).add(FACTION_KEY + faction);
    }

    private long currentDay() {
        return server.platform().gameTime() / TICKS_PER_DAY;
    }

    private long day(UUID player) {
        try {
            return server.platform().worldView(player, null).day();
        } catch (RuntimeException e) {
            return currentDay();
        }
    }

    private void toast(UUID player, RelationshipSync.Kind kind, TbId id, Tier oldTier, Tier newTier, Notify notify) {
        boolean tierChanged = newTier != null && (oldTier == null || !oldTier.id().equals(newTier.id()));
        if (notify == null || !notify.toastFor(tierChanged) || newTier == null) {
            return;
        }
        Localized name;
        if (kind == RelationshipSync.Kind.NPC) {
            Optional<NpcDefinition> definition = server.content().content().npc(id);
            Optional<OnlinePlayer> online = server.online(player);
            if (definition.isEmpty() || online.isEmpty()) {
                return;
            }
            NpcPresentation presentation = NpcPresentation.of(definition.get(),
                    server.context(player, id, null, new HashMap<>(), new SplittableRandom(random.nextLong())));
            if (!presentation.visible()) {
                return;
            }
            name = presentation.localizedName();
        } else {
            name = catalog().faction(id).map(f -> localized(f.definition().name())).orElse(Localized.plain(id.toString()));
        }
        boolean up = oldTier == null || newTier.from() > oldTier.from();
        List<RelationshipSync.Toast> list = toasts.computeIfAbsent(player, key -> new ArrayList<>());
        list.add(new RelationshipSync.Toast(kind, name.text(), newTier.plainName(), up, name.key(), newTier.localizedName().key()));
        while (list.size() > RelationshipSync.MAX_TOASTS) {
            list.remove(0);
        }
    }

    private final class Sink implements ChangeSink {
        private final UUID player;

        private Sink(UUID player) {
            this.player = player;
        }

        @Override
        public void affinityChanged(TbId npc, double old, double now, Tier oldTier, Tier newTier, Notify notify) {
            Set<UUID> sharing = server.teams().sharingRelationships(player);
            for (UUID member : sharing) {
                markNpc(member, npc);
                server.online(member).ifPresent(OnlinePlayer::markMarkersDirty);
                toast(member, RelationshipSync.Kind.NPC, npc, oldTier, newTier, notify);
            }
            String oldId = oldTier == null ? null : oldTier.id();
            String newId = newTier == null ? null : newTier.id();
            server.react("affinity change", () -> {
                TalkboxEvents.GLOBAL.affinityChanged(player, npc, old, now, oldId, newId);
                if (newTier != null && !newId.equals(oldId)) {
                    Occurrence tierChanged = new Occurrence.AffinityTierChanged(npc, oldId, newId, oldTier == null || newTier.from() > oldTier.from());
                    sharing.forEach(member -> server.triggers().post(member, tierChanged));
                }
            });
        }

        @Override
        public void reputationChanged(TbId faction, double old, double now, Tier oldTier, Tier newTier, Notify notify) {
            for (UUID member : server.teams().sharingRelationships(player)) {
                markFaction(member, faction);
                server.online(member).ifPresent(OnlinePlayer::markMarkersDirty);
                toast(member, RelationshipSync.Kind.FACTION, faction, oldTier, newTier, notify);
            }
            server.react("reputation change", () -> TalkboxEvents.GLOBAL.reputationChanged(player, faction, old, now,
                    oldTier == null ? null : oldTier.id(), newTier == null ? null : newTier.id()));
        }

        @Override
        public void giftGiven(TbId npc, TbId item, GiftCategory category, double amount) {
            markNpc(player, npc);
            server.react("gift", () -> TalkboxEvents.GLOBAL.giftGiven(player, npc, item, category == null ? null : category.id()));
        }
    }
}
