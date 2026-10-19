package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.NodeLinks;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import com.craisinlord.talkbox.core.relationship.load.RelationshipLint;
import com.craisinlord.talkbox.core.relationship.logic.AffinityTierCondition;
import com.craisinlord.talkbox.core.relationship.logic.ReputationTierCondition;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class TradeNpcLinks {
    private static final Function<ContentSet, Map<TbId, NpcDefinition>> OWNERS = TradeNpcLinks::owners;

    private TradeNpcLinks() {}

    public static Map<TbId, NpcDefinition> owners(ContentSet content) {
        Map<TbId, NpcDefinition> owners = new LinkedHashMap<>();
        List<NpcDefinition> npcs = content.npcs().stream()
                .sorted(Comparator.comparing(NpcDefinition::id))
                .collect(Collectors.toList());
        for (NpcDefinition npc : npcs) {
            for (TbId trade : trades(content, npc)) {
                owners.putIfAbsent(trade, npc);
            }
        }
        return owners;
    }

    public static Set<TbId> trades(ContentSet content, NpcDefinition npc) {
        Deque<TbId> pending = new ArrayDeque<>();
        enqueue(pending, npc.dialogue());
        enqueue(pending, npc.behavior().proximityDialogue());
        for (NpcDefinition.Variant variant : npc.variants()) {
            enqueue(pending, variant.dialogue());
        }
        Set<TbId> visited = new HashSet<>();
        Set<TbId> trades = new LinkedHashSet<>();
        while (!pending.isEmpty()) {
            TbId id = pending.removeFirst();
            if (!visited.add(id)) {
                continue;
            }
            Optional<DialogueDefinition> dialogue = content.dialogue(id);
            if (dialogue.isEmpty()) {
                continue;
            }
            for (Entry entry : dialogue.get().entries()) {
                follow(entry.target(), pending, trades);
            }
            for (Node node : dialogue.get().nodes().values()) {
                for (NodeLinks.Link link : NodeLinks.of(node)) {
                    follow(link.target(), pending, trades);
                }
            }
        }
        return trades;
    }

    public static void lintTierPrices(TradeTable table, ContentSet content, ParseContext ctx) {
        RelationshipCatalog catalog = null;
        TbId owner = null;
        Set<String> reported = new HashSet<>();
        LintSink sink = LintSink.of(ctx);
        for (int i = 0; i < table.offers().size(); i++) {
            for (PriceModifier modifier : table.offers().get(i).modifiers()) {
                Condition condition = modifier.condition();
                if (!(condition instanceof AffinityTierCondition) && !(condition instanceof ReputationTierCondition)) {
                    continue;
                }
                if (catalog == null) {
                    catalog = RelationshipLint.catalog(content);
                    NpcDefinition npc = content.derived(OWNERS).get(table.id());
                    owner = npc == null ? null : npc.id();
                }
                String location = "offers[" + i + "]";
                if (condition instanceof AffinityTierCondition affinity) {
                    TbId npc = affinity.npc() != null ? affinity.npc() : owner;
                    if (reported.add("a|" + npc + "|" + affinity.tiers())) {
                        RelationshipLint.checkAffinityTiers(npc, affinity.tiers(), catalog, location, sink);
                    }
                    if (affinity.npc() != null && content.npc(affinity.npc()).isEmpty() && reported.add("n|" + affinity.npc())) {
                        sink.warning(location, "Unknown NPC '" + affinity.npc() + "' in \"affinity_npc\"");
                    }
                } else {
                    ReputationTierCondition reputation = (ReputationTierCondition) condition;
                    if (reported.add("r|" + reputation.faction() + "|" + reputation.tiers())) {
                        RelationshipLint.checkReputationTiers(reputation.faction(), reputation.tiers(), catalog, location, sink);
                    }
                }
            }
        }
    }

    private static void follow(Target target, Deque<TbId> pending, Set<TbId> trades) {
        if (target instanceof Target.Trade trade) {
            trades.add(trade.trade());
        } else if (target instanceof Target.Dialogue dialogue) {
            pending.addLast(dialogue.dialogue());
        }
    }

    private static void enqueue(Deque<TbId> pending, TbId dialogue) {
        if (dialogue != null) {
            pending.addLast(dialogue);
        }
    }
}
