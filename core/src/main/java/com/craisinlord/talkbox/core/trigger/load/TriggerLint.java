package com.craisinlord.talkbox.core.trigger.load;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import com.craisinlord.talkbox.core.load.lint.TargetCheck;
import com.craisinlord.talkbox.core.relationship.load.RelationshipLint;
import com.craisinlord.talkbox.core.trigger.TriggerBusy;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.craisinlord.talkbox.core.world.LocalArea;
import java.util.List;

public final class TriggerLint {
    public static final double MIN_REGION_THICKNESS = 2.0;
    public static final double MAX_PLAUSIBLE_PIECE = 256.0;

    private TriggerLint() {}

    public static void check(TriggerSet set, ContentSet content, ParseContext ctx) {
        if (set.triggers().isEmpty()) {
            ctx.at("triggers").warn("This trigger set has no triggers");
        }
        TargetCheck targets = new TargetCheck(content);
        LintSink sink = LintSink.of(ctx);
        for (int i = 0; i < set.triggers().size(); i++) {
            checkTrigger(set.triggers().get(i), ctx.at("triggers").at(i), content, targets, sink);
        }
    }

    private static void checkTrigger(TriggerDefinition trigger, ParseContext ctx, ContentSet content, TargetCheck targets, LintSink sink) {
        TriggerEvent event = trigger.event();
        if (!trigger.explicitId()) {
            ctx.at("id").warn("Trigger has no \"id\"; its memory is keyed by its event and \"start\" and is lost when those change");
        }
        if (trigger.once() && trigger.cooldownTicks() > 0) {
            ctx.at("cooldown").warn("\"cooldown\" has no effect on a trigger that fires \"once\"");
        }
        if (trigger.once() && trigger.maxPerDay() > 0) {
            ctx.at("max_per_day").warn("\"max_per_day\" has no effect on a trigger that fires \"once\"");
        }
        if (trigger.consume() > 0 && !(event instanceof TriggerEvent.ItemUse)) {
            ctx.at("consume").warn("\"consume\" only applies to item_use triggers");
        }
        if (!trigger.hasEffect()) {
            ctx.warn("Trigger '" + trigger.key() + "' has neither \"start\" nor \"actions\" and does nothing");
        }
        if (trigger.start() != null) {
            targets.check(null, trigger.start(), ctx.at("start").location(), sink);
        }
        if (trigger.npc() != null && content.npc(trigger.npc()).isEmpty()) {
            ctx.at("npc").error("Unknown NPC '" + trigger.npc() + "'");
        }
        if (trigger.requireNpc() && trigger.npc() == null) {
            ctx.at("require_npc").warn("\"require_npc\" needs an \"npc\"");
        }
        if (trigger.busy() == TriggerBusy.INTERRUPT && trigger.priority() <= 0) {
            ctx.at("busy").info("\"interrupt\" only replaces conversations with a lower priority; player interactions use 0, so set a priority of 1 or more");
        }
        if (event instanceof TriggerEvent.Quest quest && quest.quest() != null && !content.contains(ContentCategories.QUEST, quest.quest())) {
            ctx.at("event").at("quest").warn("Unknown quest '" + quest.quest() + "'");
        }
        if (event instanceof TriggerEvent.Region region && region.inPiece()) {
            LocalArea area = region.piece().area();
            if (area != null && area.largestSpan() > MAX_PLAUSIBLE_PIECE) {
                ctx.at("event").info("The " + (area instanceof LocalArea.Sphere ? "sphere" : "box") + " spans more than " + (int) MAX_PLAUSIBLE_PIECE
                        + " blocks, larger than any plausible piece; it only counts inside the piece's own box");
            }
            if (area != null && area.minHorizontalThickness() < MIN_REGION_THICKNESS) {
                ctx.at("event").info("Region is thinner than " + (int) MIN_REGION_THICKNESS
                        + " blocks; movement is sampled about once a second, so players can cross it unseen");
            }
        } else if (event instanceof TriggerEvent.Region region) {
            if (region.dimension() == null) {
                ctx.at("event").info("Region without \"dimension\" matches the same coordinates in every dimension");
            }
            if (region.area().minHorizontalThickness() < MIN_REGION_THICKNESS) {
                ctx.at("event").info("Region is thinner than " + (int) MIN_REGION_THICKNESS
                        + " blocks; movement is sampled about once a second, so players can cross it unseen");
            }
        }
        if (event instanceof TriggerEvent.AffinityTier tier) {
            if (tier.npc() != null && content.npc(tier.npc()).isEmpty()) {
                ctx.at("event").at("npc").warn("Unknown NPC '" + tier.npc() + "'");
            }
            if (tier.tier() != null) {
                RelationshipLint.checkAffinityTiers(tier.npc(), List.of(tier.tier()), RelationshipLint.catalog(content), "event.tier", LintSink.of(ctx));
            }
        }
        if (event instanceof TriggerEvent.NpcDied died && died.npc() != null && content.npc(died.npc()).isEmpty()) {
            ctx.at("event").at("npc").warn("Unknown NPC '" + died.npc() + "'");
        }
        if (event instanceof TriggerEvent.NpcRespawned returned && returned.npc() != null && content.npc(returned.npc()).isEmpty()) {
            ctx.at("event").at("npc").warn("Unknown NPC '" + returned.npc() + "'");
        }
        if (event instanceof TriggerEvent.Join join && join.first() && trigger.once()) {
            ctx.at("once").info("\"once\" is redundant on first_join");
        }
    }
}
