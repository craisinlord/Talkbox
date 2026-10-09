package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.authoring.AuthoringArgs;
import com.craisinlord.talkbox.core.authoring.AuthoringTools;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;

public final class AuthoringCommands {
    static final String ARG_ARGS = "args";
    static final String ARG_SCOPE = "scope";

    private AuthoringCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> dev() {
        return Commands.literal("dev")
                .then(Commands.literal("watch")
                        .executes(ctx -> devWatch(ctx, null))
                        .then(Commands.literal("on").executes(ctx -> devWatch(ctx, Boolean.TRUE)))
                        .then(Commands.literal("off").executes(ctx -> devWatch(ctx, Boolean.FALSE))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> export() {
        return Commands.literal("export")
                .then(Commands.literal("script")
                        .executes(ctx -> script(ctx, null))
                        .then(Commands.argument(ARG_ARGS, StringArgumentType.greedyString())
                                .suggests(withFormats(AuthoringTools.SCRIPT_FORMATS))
                                .executes(ctx -> script(ctx, StringArgumentType.getString(ctx, ARG_ARGS)))))
                .then(Commands.literal("graph")
                        .then(Commands.argument(ARG_ARGS, StringArgumentType.greedyString())
                                .suggests(withFormats(AuthoringTools.GRAPH_FORMATS))
                                .executes(ctx -> graph(ctx, StringArgumentType.getString(ctx, ARG_ARGS)))))
                .then(Commands.literal("lang")
                        .executes(ctx -> lang(ctx, null))
                        .then(Commands.argument(ARG_ARGS, StringArgumentType.greedyString())
                                .suggests(withFormats(AuthoringTools.LANG_FORMATS))
                                .executes(ctx -> lang(ctx, StringArgumentType.getString(ctx, ARG_ARGS)))))
                .then(Commands.literal("stats")
                        .executes(ctx -> exportStats(ctx, null))
                        .then(Commands.argument(ARG_SCOPE, StringArgumentType.greedyString())
                                .suggests(withFormats(List.of()))
                                .executes(ctx -> exportStats(ctx, StringArgumentType.getString(ctx, ARG_SCOPE)))));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> stats() {
        return Commands.literal("stats")
                .executes(ctx -> stats(ctx, null))
                .then(Commands.argument(ARG_SCOPE, StringArgumentType.greedyString())
                        .suggests(withFormats(List.of()))
                        .executes(ctx -> stats(ctx, StringArgumentType.getString(ctx, ARG_SCOPE))));
    }

    private static SuggestionProvider<CommandSourceStack> withFormats(List<String> formats) {
        return (ctx, builder) -> {
            List<String> scopes = Talkbox.isInitialized() ? Talkbox.runtime().hooks().exportScopeSuggestions() : List.of();
            return SharedSuggestionProvider.suggest(AuthoringArgs.suggestions(builder.getRemaining(), scopes, formats), builder);
        };
    }

    private static int devWatch(CommandContext<CommandSourceStack> ctx, Boolean enabled) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.devWatch(actor, enabled));
    }

    private static int script(CommandContext<CommandSourceStack> ctx, String text) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        AuthoringArgs args;
        try {
            args = AuthoringArgs.parse(text, AuthoringTools.SCRIPT_FORMATS);
        } catch (IllegalArgumentException e) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(e.getMessage()));
        }
        return TalkboxCommands.forward(ctx, hooks -> hooks.exportScript(actor, args.scope(), args.format()));
    }

    private static int graph(CommandContext<CommandSourceStack> ctx, String text) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        AuthoringArgs args;
        try {
            args = AuthoringArgs.parse(text, AuthoringTools.GRAPH_FORMATS);
        } catch (IllegalArgumentException e) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(e.getMessage()));
        }
        return TalkboxCommands.forward(ctx, hooks -> hooks.exportGraph(actor, args.scope(), args.format()));
    }

    private static int lang(CommandContext<CommandSourceStack> ctx, String text) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        AuthoringArgs args;
        try {
            args = AuthoringArgs.parse(text, AuthoringTools.LANG_FORMATS);
        } catch (IllegalArgumentException e) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(e.getMessage()));
        }
        return TalkboxCommands.forward(ctx, hooks -> hooks.exportLang(actor, args.scope(), args.format()));
    }

    private static int exportStats(CommandContext<CommandSourceStack> ctx, String scope) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.exportStats(actor, scope == null ? null : scope.strip()));
    }

    private static int stats(CommandContext<CommandSourceStack> ctx, String scope) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.stats(actor, scope == null ? null : scope.strip()));
    }
}
