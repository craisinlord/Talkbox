package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.server.hooks.ServerHooks;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;

public final class AnimationCommands {
    static final String ARG_NAME = "name";
    private static final String NOT_AN_NPC = "That entity is not a Talkbox NPC";

    private interface Play {
        CommandFeedback play(ServerHooks hooks, NpcHandle npc, String text);
    }

    private AnimationCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> gesture() {
        return command("gesture", ServerHooks::gestureSuggestions, ServerHooks::playGesture);
    }

    static LiteralArgumentBuilder<CommandSourceStack> emote() {
        return command("emote", ServerHooks::emoteSuggestions, ServerHooks::playEmote);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> command(String name, Function<ServerHooks, List<String>> suggestions, Play play) {
        return Commands.literal(name)
                .then(Commands.argument(TalkboxCommands.ARG_ENTITY, EntityArgument.entity())
                        .then(Commands.argument(ARG_NAME, StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                                        ? suggestions.apply(Talkbox.runtime().hooks()) : List.of(), builder))
                                .executes(ctx -> run(ctx, play))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, Play play) throws CommandSyntaxException {
        Optional<NpcHandle> npc = Talkbox.runtime().bindings().handle(EntityArgument.getEntity(ctx, TalkboxCommands.ARG_ENTITY));
        if (npc.isEmpty()) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(NOT_AN_NPC));
        }
        String text = StringArgumentType.getString(ctx, ARG_NAME);
        return TalkboxCommands.forward(ctx, hooks -> play.play(hooks, npc.get(), text));
    }
}
