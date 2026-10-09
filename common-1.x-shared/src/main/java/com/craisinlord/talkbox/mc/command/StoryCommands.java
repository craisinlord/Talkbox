package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.command.PlayerTargets.Target;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.world.entity.Entity;

public final class StoryCommands {
    static final String ARG_SEQUENCE = "sequence";
    static final String ARG_EVENT = "event";
    static final String ARG_ID = "id";
    static final String ARG_SET = "set";
    static final String ARG_TRIGGER = "trigger";
    private static final String NOT_AN_NPC = "That entity is not bound to a Talkbox NPC";
    private static final String BEHAVIOR_STATUS = "status";
    private static final List<String> BEHAVIOR_ACTIONS = List.of(BEHAVIOR_STATUS, "stop", "home", "sethome");

    private StoryCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> sequence() {
        return Commands.literal("sequence")
                .then(PlayerTargets.argument()
                        .then(Commands.argument(ARG_SEQUENCE, ResourceLocationArgument.id()).suggests(sequences())
                                .executes(StoryCommands::runSequence)));
    }

    static LiteralArgumentBuilder<CommandSourceStack> bark() {
        return Commands.literal("bark")
                .then(PlayerTargets.argument()
                        .then(Commands.argument(ARG_EVENT, ResourceLocationArgument.id())
                                .executes(ctx -> runBark(ctx, false)))
                        .then(Commands.argument(TalkboxCommands.ARG_NPC, EntityArgument.entity())
                                .then(Commands.argument(ARG_EVENT, ResourceLocationArgument.id())
                                        .executes(ctx -> runBark(ctx, true)))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> event() {
        return Commands.literal("event")
                .then(PlayerTargets.argument()
                        .then(Commands.argument(ARG_ID, ResourceLocationArgument.id())
                                .executes(StoryCommands::runEvent)));
    }

    static LiteralArgumentBuilder<CommandSourceStack> trades() {
        return Commands.literal("trades")
                .then(Commands.literal("reset")
                        .then(PlayerTargets.argument()
                                .executes(ctx -> runReset(ctx, false))
                                .then(Commands.literal("global").executes(ctx -> runReset(ctx, true)))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> resume() {
        return Commands.literal("resume")
                .then(PlayerTargets.argument()
                        .executes(ctx -> runResume(ctx, "list", false))
                        .then(Commands.literal("list").executes(ctx -> runResume(ctx, "list", false)))
                        .then(Commands.literal("clear")
                                .executes(ctx -> runResume(ctx, "clear", false))
                                .then(Commands.argument(ARG_ID, ResourceLocationArgument.id()).suggests(TalkboxCommands.ids(ContentCategories.NPC))
                                        .executes(ctx -> runResume(ctx, "clear", true)))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> behavior() {
        RequiredArgumentBuilder<CommandSourceStack, EntitySelector> entity = Commands.argument(TalkboxCommands.ARG_ENTITY, EntityArgument.entity())
                .executes(ctx -> runBehavior(ctx, BEHAVIOR_STATUS));
        for (String action : BEHAVIOR_ACTIONS) {
            entity.then(Commands.literal(action).executes(ctx -> runBehavior(ctx, action)));
        }
        return Commands.literal("behavior").then(entity);
    }

    static LiteralArgumentBuilder<CommandSourceStack> respawn() {
        return Commands.literal("respawn")
                .executes(ctx -> runRespawn(ctx, "list", false))
                .then(Commands.literal("list").executes(ctx -> runRespawn(ctx, "list", false)))
                .then(Commands.literal("now")
                        .then(Commands.argument(TalkboxCommands.ARG_NPC, ResourceLocationArgument.id()).suggests(respawning())
                                .executes(ctx -> runRespawn(ctx, "now", true))))
                .then(Commands.literal("cancel")
                        .then(Commands.argument(TalkboxCommands.ARG_NPC, ResourceLocationArgument.id()).suggests(respawning())
                                .executes(ctx -> runRespawn(ctx, "cancel", true))));
    }

    private static SuggestionProvider<CommandSourceStack> respawning() {
        return (ctx, builder) -> SharedSuggestionProvider.suggestResource(Talkbox.isInitialized()
                ? Talkbox.runtime().hooks().respawnSuggestions().stream().map(McIds::toLocation).toList() : List.of(), builder);
    }

    private static int runRespawn(CommandContext<CommandSourceStack> ctx, String action, boolean withNpc) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        TbId npc = withNpc ? TalkboxCommands.id(ctx, TalkboxCommands.ARG_NPC) : null;
        return TalkboxCommands.forward(ctx, hooks -> hooks.respawn(actor, action, npc));
    }

    static LiteralArgumentBuilder<CommandSourceStack> triggers() {
        return Commands.literal("triggers")
                .then(Commands.literal("list")
                        .executes(ctx -> runTriggers(ctx, "list", false, false, false, false))
                        .then(PlayerTargets.argument()
                                .executes(ctx -> runTriggers(ctx, "list", true, false, false, false))))
                .then(Commands.literal("reset")
                        .then(PlayerTargets.argument()
                                .executes(ctx -> runTriggers(ctx, "reset", true, false, false, false))
                                .then(Commands.argument(ARG_SET, ResourceLocationArgument.id()).suggests(triggerSets())
                                        .executes(ctx -> runTriggers(ctx, "reset", true, true, false, false))
                                        .then(Commands.argument(ARG_TRIGGER, StringArgumentType.string())
                                                .executes(ctx -> runTriggers(ctx, "reset", true, true, true, false))))))
                .then(Commands.literal("fire")
                        .then(PlayerTargets.argument()
                                .then(Commands.argument(ARG_SET, ResourceLocationArgument.id()).suggests(triggerSets())
                                        .then(Commands.argument(ARG_TRIGGER, StringArgumentType.string())
                                                .executes(ctx -> runTriggers(ctx, "fire", true, true, true, false))
                                                .then(Commands.literal("force")
                                                        .executes(ctx -> runTriggers(ctx, "fire", true, true, true, true)))))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> regions() {
        return Commands.literal("regions")
                .executes(ctx -> runRegions(ctx, false))
                .then(PlayerTargets.argument()
                        .executes(ctx -> runRegions(ctx, true)));
    }

    private static int runTriggers(CommandContext<CommandSourceStack> ctx, String action, boolean withPlayer, boolean withSet, boolean withId,
            boolean force) throws CommandSyntaxException {
        List<Target> players = withPlayer ? PlayerTargets.online(ctx) : List.of();
        TbId set = withSet ? TalkboxCommands.id(ctx, ARG_SET) : null;
        String id = withId ? StringArgumentType.getString(ctx, ARG_TRIGGER) : null;
        CommandActor actor = Feedback.actor(ctx.getSource());
        if (!withPlayer) {
            return TalkboxCommands.forward(ctx, hooks -> hooks.triggers(actor, actor.playerOrNull(), action, set, id, force));
        }
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.triggers(actor, player, action, set, id, force));
    }

    private static int runRegions(CommandContext<CommandSourceStack> ctx, boolean withPlayer) throws CommandSyntaxException {
        CommandActor actor = Feedback.actor(ctx.getSource());
        if (!withPlayer) {
            return TalkboxCommands.forward(ctx, hooks -> hooks.regions(actor, null));
        }
        return PlayerTargets.each(ctx, PlayerTargets.online(ctx), (hooks, player) -> hooks.regions(actor, player));
    }

    private static SuggestionProvider<CommandSourceStack> triggerSets() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                ? Talkbox.runtime().hooks().triggerSetSuggestions() : List.of(), builder);
    }

    private static int runBehavior(CommandContext<CommandSourceStack> ctx, String action) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, TalkboxCommands.ARG_ENTITY);
        NpcHandle npc = Talkbox.runtime().bindings().handle(entity).orElse(null);
        if (npc == null) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(NOT_AN_NPC));
        }
        CommandActor actor = Feedback.actor(ctx.getSource());
        return TalkboxCommands.forward(ctx, hooks -> hooks.behavior(actor, npc, action, null));
    }

    private static SuggestionProvider<CommandSourceStack> sequences() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                ? Talkbox.runtime().hooks().sequenceSuggestions() : List.of(), builder);
    }

    private static int runSequence(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId sequence = TalkboxCommands.id(ctx, ARG_SEQUENCE);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.sequence(actor, player, sequence));
    }

    private static int runBark(CommandContext<CommandSourceStack> ctx, boolean withNpc) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId event = TalkboxCommands.id(ctx, ARG_EVENT);
        NpcHandle npc = null;
        if (withNpc) {
            Entity entity = EntityArgument.getEntity(ctx, TalkboxCommands.ARG_NPC);
            npc = Talkbox.runtime().bindings().handle(entity).orElse(null);
            if (npc == null) {
                return Feedback.send(ctx.getSource(), CommandFeedback.error(NOT_AN_NPC));
            }
        }
        NpcHandle target = npc;
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.bark(actor, player, target, event));
    }

    private static int runEvent(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId event = TalkboxCommands.id(ctx, ARG_ID);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.event(actor, player, event));
    }

    private static int runResume(CommandContext<CommandSourceStack> ctx, String action, boolean withId) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        TbId id = withId ? TalkboxCommands.id(ctx, ARG_ID) : null;
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.resume(actor, player, action, id));
    }

    private static int runReset(CommandContext<CommandSourceStack> ctx, boolean global) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.online(ctx);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.resetTrades(actor, player, global));
    }
}
