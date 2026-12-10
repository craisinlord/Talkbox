package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;

final class BattleCommands {
    static final String ARG_BATTLE = "battle";
    private static final String START = "start";
    private static final String STOP = "stop";
    private static final String LIST = "list";
    private static final String ALL = "all";

    private BattleCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> battle() {
        return Commands.literal("battle")
                .then(Commands.literal(START)
                        .then(Commands.argument(ARG_BATTLE, ResourceLocationArgument.id()).suggests(battles())
                                .executes(ctx -> startForSelf(ctx))
                                .then(PlayerTargets.argument()
                                        .executes(ctx -> forPlayers(ctx, START, TalkboxCommands.id(ctx, ARG_BATTLE))))))
                .then(Commands.literal(STOP)
                        .then(Commands.literal(ALL)
                                .executes(ctx -> forEveryone(ctx, STOP, null))
                                .then(PlayerTargets.argument().executes(ctx -> forPlayers(ctx, STOP, null))))
                        .then(Commands.argument(ARG_BATTLE, ResourceLocationArgument.id()).suggests(battles())
                                .executes(ctx -> forEveryone(ctx, STOP, TalkboxCommands.id(ctx, ARG_BATTLE)))
                                .then(PlayerTargets.argument()
                                        .executes(ctx -> forPlayers(ctx, STOP, TalkboxCommands.id(ctx, ARG_BATTLE))))))
                .then(Commands.literal(LIST).executes(ctx -> forEveryone(ctx, LIST, null)));
    }

    private static SuggestionProvider<CommandSourceStack> battles() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                ? Talkbox.runtime().hooks().battleSuggestions() : List.of(), builder);
    }

    private static int startForSelf(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID player = ctx.getSource().getPlayerOrException().getUUID();
        TbId battle = TalkboxCommands.id(ctx, ARG_BATTLE);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.battle(actor, START, player, battle));
    }

    private static int forPlayers(CommandContext<CommandSourceStack> ctx, String action, TbId battle) throws CommandSyntaxException {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, PlayerTargets.online(ctx), (hooks, player) -> hooks.battle(actor, action, player, battle));
    }

    private static int forEveryone(CommandContext<CommandSourceStack> ctx, String action, TbId battle) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.battle(actor, action, null, battle));
    }
}
