package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.server.CommandTargets;
import com.craisinlord.talkbox.mc.command.PlayerTargets.Target;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;

public final class RelationshipCommands {
    static final String ARG_FACTION = "faction";
    static final String ARG_AMOUNT = "amount";
    private static final String SET = "set";
    private static final String ADD = "add";
    private static final String RESET = "reset";

    private RelationshipCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> relationship() {
        return Commands.literal("relationship")
                .then(PlayerTargets.argument()
                        .executes(ctx -> runRelationship(ctx, false, null, false))
                        .then(Commands.literal(RESET).executes(ctx -> resetRelationships(ctx, false))
                                .then(Commands.literal(TalkboxCommands.CONFIRM).executes(ctx -> resetRelationships(ctx, true))))
                        .then(Commands.argument(TalkboxCommands.ARG_NPC, ResourceLocationArgument.id()).suggests(TalkboxCommands.ids(ContentCategories.NPC))
                                .executes(ctx -> runRelationship(ctx, true, null, false))
                                .then(Commands.literal(SET).then(amount().executes(ctx -> runRelationship(ctx, true, SET, true))))
                                .then(Commands.literal(ADD).then(amount().executes(ctx -> runRelationship(ctx, true, ADD, true))))
                                .then(Commands.literal(RESET).executes(ctx -> runRelationship(ctx, true, RESET, false)))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> reputation() {
        return Commands.literal("reputation")
                .then(PlayerTargets.argument()
                        .executes(ctx -> runReputation(ctx, false, null, false))
                        .then(Commands.argument(ARG_FACTION, ResourceLocationArgument.id()).suggests(factions())
                                .executes(ctx -> runReputation(ctx, true, null, false))
                                .then(Commands.literal(SET).then(amount().executes(ctx -> runReputation(ctx, true, SET, true))))
                                .then(Commands.literal(ADD).then(amount().executes(ctx -> runReputation(ctx, true, ADD, true))))
                                .then(Commands.literal(RESET).executes(ctx -> runReputation(ctx, true, RESET, false)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> amount() {
        return Commands.argument(ARG_AMOUNT, DoubleArgumentType.doubleArg(-1_000_000, 1_000_000));
    }

    private static int resetRelationships(CommandContext<CommandSourceStack> ctx, boolean confirmed) throws CommandSyntaxException {
        int players = PlayerTargets.online(ctx).size();
        if (CommandTargets.needsConfirmation(players, confirmed)) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(CommandTargets.confirmation("Resetting affinity", players, ctx.getInput())));
        }
        return runRelationship(ctx, false, RESET, false);
    }

    private static int runRelationship(CommandContext<CommandSourceStack> ctx, boolean withNpc, String action, boolean withAmount)
            throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId npc = withNpc ? TalkboxCommands.id(ctx, TalkboxCommands.ARG_NPC) : null;
        Double amount = withAmount ? DoubleArgumentType.getDouble(ctx, ARG_AMOUNT) : null;
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.relationship(actor, player, npc, action, amount));
    }

    private static int runReputation(CommandContext<CommandSourceStack> ctx, boolean withFaction, String action, boolean withAmount)
            throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId faction = withFaction ? TalkboxCommands.id(ctx, ARG_FACTION) : null;
        Double amount = withAmount ? DoubleArgumentType.getDouble(ctx, ARG_AMOUNT) : null;
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.reputation(actor, player, faction, action, amount));
    }

    private static SuggestionProvider<CommandSourceStack> factions() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                ? Talkbox.runtime().hooks().factionSuggestions() : List.of(), builder);
    }
}
