package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.server.CommandTargets;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.server.hooks.ServerHooks;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;

final class PlayerTargets {
    record Target(UUID id, String name) {}

    private PlayerTargets() {}

    static RequiredArgumentBuilder<CommandSourceStack, EntitySelector> argument() {
        return Commands.argument(TalkboxCommands.ARG_PLAYER, EntityArgument.players());
    }

    static List<Target> online(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return EntityArgument.getPlayers(ctx, TalkboxCommands.ARG_PLAYER).stream()
                .map(player -> new Target(player.getUUID(), player.getScoreboardName())).toList();
    }

    static List<Target> known(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Optional<String> name = CommandTargets.offlineName(text(ctx));
        if (name.isEmpty() || !EntityArgument.getOptionalPlayers(ctx, TalkboxCommands.ARG_PLAYER).isEmpty()) {
            return online(ctx);
        }
        GameProfile profile = Optional.ofNullable(ctx.getSource().getServer().getProfileCache()).flatMap(cache -> cache.get(name.get()))
                .orElseThrow(GameProfileArgument.ERROR_UNKNOWN_PLAYER::create);
        return List.of(new Target(profile.getId(), profile.getName()));
    }

    static int each(CommandContext<CommandSourceStack> ctx, List<Target> targets, BiFunction<ServerHooks, UUID, CommandFeedback> call) {
        int succeeded = 0;
        for (Target target : targets) {
            CommandFeedback[] result = {CommandFeedback.error(TalkboxCommands.NO_FEEDBACK)};
            Talkbox.runtime().safely("command", hooks -> result[0] = call.apply(hooks, target.id()));
            List<String> lines = CommandTargets.label(target.name(), result[0].lines(), targets.size());
            succeeded += Feedback.send(ctx.getSource(), new CommandFeedback(result[0].success(), lines));
        }
        return succeeded;
    }

    private static String text(CommandContext<CommandSourceStack> ctx) {
        for (ParsedCommandNode<CommandSourceStack> node : ctx.getNodes()) {
            if (TalkboxCommands.ARG_PLAYER.equals(node.getNode().getName())) {
                return node.getRange().get(ctx.getInput());
            }
        }
        return "";
    }
}
