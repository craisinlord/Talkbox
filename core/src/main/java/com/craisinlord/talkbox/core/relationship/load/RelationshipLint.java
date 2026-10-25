package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.NodeLinks;
import com.craisinlord.talkbox.core.load.lint.LintReport;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.builtin.AllCondition;
import com.craisinlord.talkbox.core.logic.builtin.AnyCondition;
import com.craisinlord.talkbox.core.logic.builtin.NotCondition;
import com.craisinlord.talkbox.core.relationship.FactionDefinition;
import com.craisinlord.talkbox.core.relationship.Membership;
import com.craisinlord.talkbox.core.relationship.NpcRelationship;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import com.craisinlord.talkbox.core.relationship.RelationshipProfile;
import com.craisinlord.talkbox.core.relationship.logic.AffinityTierCondition;
import com.craisinlord.talkbox.core.relationship.logic.ReputationTierCondition;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class RelationshipLint {
    private static final Function<ContentSet, RelationshipCatalog> CATALOG = RelationshipCatalog::of;

    private RelationshipLint() {}

    public static RelationshipCatalog catalog(ContentSet content) {
        return content == null ? RelationshipCatalog.EMPTY : content.derived(CATALOG);
    }

    public static void checkProfile(RelationshipProfile profile, ContentSet content, ParseContext ctx) {
        if (profile.tiers().isEmpty()) {
            ctx.at("tiers").warn("This profile has no tiers; tier conditions never pass for it");
        }
    }

    public static void checkFaction(FactionDefinition faction, ContentSet content, ParseContext ctx) {
        RelationshipCatalog catalog = catalog(content);
        if (catalog.profilesLoaded() && faction.profile() != null && !catalog.hasProfile(faction.profile())) {
            ctx.at("profile").error("Unknown relationship profile '" + faction.profile() + "'");
        }
        RelationshipProfile profile = catalog.profile(faction.profileOrDefault());
        if (faction.start() != null && (faction.start() < profile.min() || faction.start() > profile.max())) {
            ctx.at("start").error("\"start\" (" + faction.start() + ") is outside the profile range " + profile.min() + ".." + profile.max());
        }
        for (TbId other : faction.relations().keySet()) {
            if (other.equals(faction.id())) {
                ctx.at("relations").at(other.toString()).error("A faction cannot have a relation to itself");
            } else if (!catalog.factionDefinitions().containsKey(other)) {
                ctx.at("relations").at(other.toString()).warn("Unknown faction '" + other + "'");
            }
        }
        if (catalog.members(faction.id()).isEmpty()) {
            ctx.info("No NPC belongs to this faction; its reputation only changes through add_reputation and relations");
        }
    }

    public static void checkNpc(NpcDefinition npc, ContentSet content, LintSink sink) {
        NpcRelationship relationship = npc.relationship();
        if (relationship == null || relationship == NpcRelationship.NONE) {
            return;
        }
        RelationshipCatalog catalog = catalog(content);
        if (catalog.profilesLoaded() && relationship.profile() != null && !catalog.hasProfile(relationship.profile())) {
            sink.error("relationship.profile", "Unknown relationship profile '" + relationship.profile() + "'");
        }
        RelationshipProfile profile = catalog.profile(relationship.profileOrDefault());
        Double start = relationship.startOverride();
        if (start != null && (start < profile.min() || start > profile.max())) {
            sink.error("relationship.start", "\"start\" (" + start + ") is outside the profile range " + profile.min() + ".." + profile.max());
        }
        if (relationship.tiersOverride() != null) {
            ProfileParser.checkTierRange(relationship.tiersOverride(), profile.min(), profile.max(), sink.context().at("relationship").at("tiers"));
        }
        List<Membership> memberships = relationship.memberships();
        for (int i = 0; i < memberships.size(); i++) {
            TbId faction = memberships.get(i).faction();
            if (catalog.factionsLoaded() && !catalog.factionDefinitions().containsKey(faction)) {
                sink.error("relationship.factions[" + i + "]", "Unknown faction '" + faction + "'");
            }
        }
    }

    public static void checkContent(ContentSet content, LintReport report) {
        Collection<DialogueDefinition> dialogues = content.dialogues();
        if (dialogues.isEmpty()) {
            return;
        }
        RelationshipCatalog catalog = catalog(content);
        Set<TbId> used = dialoguesUsedByNpcs(content);
        for (DialogueDefinition dialogue : dialogues) {
            LintSink sink = report.sink(ContentKey.dialogue(dialogue.id()));
            List<Entry> entries = dialogue.entries();
            for (int i = 0; i < entries.size(); i++) {
                checkCondition(entries.get(i).condition(), "entries[" + i + "].when", catalog, sink);
            }
            for (Node node : dialogue.nodes().values()) {
                String base = "nodes." + node.id();
                if (node instanceof Node.Gift gift) {
                    if (gift.npc() == null && !used.contains(dialogue.id())) {
                        sink.warning(base, "Gift node in a dialogue that no NPC uses and without an \"npc\"; it always goes to \"then\"");
                    }
                    if (gift.npc() != null && content.npc(gift.npc()).isEmpty()) {
                        sink.warning(base + ".npc", "Unknown NPC '" + gift.npc() + "'");
                    }
                } else if (node instanceof Node.Lines lines) {
                    for (int i = 0; i < lines.lines().size(); i++) {
                        Line line = lines.lines().get(i);
                        checkCondition(line.condition(), base + ".lines[" + i + "].if", catalog, sink);
                    }
                } else if (node instanceof Node.Choices choices) {
                    for (int i = 0; i < choices.choices().size(); i++) {
                        Choice choice = choices.choices().get(i);
                        checkCondition(choice.condition(), base + ".choices[" + i + "].if", catalog, sink);
                    }
                } else if (node instanceof Node.BranchNode branch) {
                    for (int i = 0; i < branch.branches().size(); i++) {
                        checkCondition(branch.branches().get(i).condition(), base + ".branches[" + i + "].if", catalog, sink);
                    }
                }
            }
        }
    }

    public static void checkCondition(Condition condition, String location, RelationshipCatalog catalog, LintSink sink) {
        visit(condition, (tierCondition, where) -> {
            if (tierCondition instanceof AffinityTierCondition affinity) {
                checkAffinityTiers(affinity.npc(), affinity.tiers(), catalog, location, sink);
            } else if (tierCondition instanceof ReputationTierCondition reputation) {
                checkReputationTiers(reputation.faction(), reputation.tiers(), catalog, location, sink);
            }
        }, location);
    }

    public static void checkAffinityTiers(TbId npc, Collection<String> tiers, RelationshipCatalog catalog, String location, LintSink sink) {
        if (!catalog.profilesLoaded()) {
            return;
        }
        Set<String> known = npc == null ? catalog.allTierIds() : catalog.npc(npc).tiers().ids();
        for (String tier : tiers) {
            if (!known.contains(tier)) {
                sink.warning(location, "Tier '" + tier + "' is not defined by " + (npc == null ? "any relationship profile" : "the profile of " + npc));
            }
        }
    }

    public static void checkReputationTiers(TbId faction, Collection<String> tiers, RelationshipCatalog catalog, String location, LintSink sink) {
        if (!catalog.factionsLoaded()) {
            return;
        }
        Optional<RelationshipCatalog.EffectiveFaction> effective = catalog.faction(faction);
        if (effective.isEmpty()) {
            sink.warning(location, "Unknown faction '" + faction + "'");
            return;
        }
        Set<String> known = effective.get().tiers().ids();
        for (String tier : tiers) {
            if (!known.contains(tier)) {
                sink.warning(location, "Tier '" + tier + "' is not defined by the profile of faction " + faction);
            }
        }
    }

    private static void visit(Condition condition, BiConsumer<Condition, String> found, String location) {
        if (condition == null) {
            return;
        }
        if (condition instanceof AllCondition all) {
            all.children().forEach(child -> visit(child, found, location));
        } else if (condition instanceof AnyCondition any) {
            any.children().forEach(child -> visit(child, found, location));
        } else if (condition instanceof NotCondition not) {
            visit(not.child(), found, location);
        } else if (condition instanceof AffinityTierCondition || condition instanceof ReputationTierCondition) {
            found.accept(condition, location);
        }
    }

    public static Set<TbId> dialoguesUsedByNpcs(ContentSet content) {
        Deque<TbId> pending = new ArrayDeque<>();
        for (NpcDefinition npc : content.npcs()) {
            enqueue(pending, npc.dialogue());
            enqueue(pending, npc.behavior().proximityDialogue());
            for (NpcDefinition.Variant variant : npc.variants()) {
                enqueue(pending, variant.dialogue());
            }
        }
        Set<TbId> visited = new HashSet<>();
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
                follow(entry.target(), pending);
            }
            for (Node node : dialogue.get().nodes().values()) {
                for (NodeLinks.Link link : NodeLinks.of(node)) {
                    follow(link.target(), pending);
                }
            }
        }
        return visited;
    }

    private static void follow(Target target, Deque<TbId> pending) {
        if (target instanceof Target.Dialogue dialogue) {
            pending.addLast(dialogue.dialogue());
        }
    }

    private static void enqueue(Deque<TbId> pending, TbId dialogue) {
        if (dialogue != null) {
            pending.addLast(dialogue);
        }
    }
}
