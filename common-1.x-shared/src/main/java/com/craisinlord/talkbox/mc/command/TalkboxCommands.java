package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.server.CommandTargets;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.server.hooks.ServerHooks;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxPermissions;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.command.PlayerTargets.Target;
import com.craisinlord.talkbox.mc.content.TalkboxContentReloader;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.craisinlord.talkbox.mc.interact.WandActions;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

public final class TalkboxCommands {
    public static final String ROOT = "talkbox";
    static final String ARG_TARGETS = "targets";
    static final String ARG_DIALOGUE = "dialogue";
    static final String ARG_NODE = "node";
    static final String ARG_NPC = "npc";
    static final String ARG_POS = "pos";
    static final String ARG_ENTITY_TYPE = "entity_type";
    static final String ARG_ENTITY = "entity";
    static final String ARG_PLAYER = "player";
    static final String ARG_QUEST = "quest";
    static final String ARG_MARKUP = "markup";
    static final String ARG_ACTION = "action";
    static final String ARG_PIECE = "piece";
    static final String CONFIRM = CommandTargets.CONFIRM;
    static final String NO_FEEDBACK = "The Talkbox server runtime returned no feedback; see the server log";

    private TalkboxCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(ROOT).requires(source -> TalkboxPermissions.hasAnyCommand(source) || isOwner(source));
        add(root, TalkboxPermission.COMMAND_RELOAD, Commands.literal("reload").executes(TalkboxCommands::reload));
        add(root, TalkboxPermission.COMMAND_LINT, Commands.literal("lint").executes(ctx -> forward(ctx, hooks -> hooks.lint(Feedback.actor(ctx.getSource())))));
        add(root, TalkboxPermission.COMMAND_INTEGRATIONS, Commands.literal("integrations").executes(ctx -> Feedback.send(ctx.getSource(), new CommandFeedback(true, Integrations.GLOBAL.describe()))));
        add(root, TalkboxPermission.COMMAND_START, Commands.literal("start")
                .then(Commands.argument(ARG_TARGETS, EntityArgument.players())
                        .then(Commands.argument(ARG_DIALOGUE, ResourceLocationArgument.id()).suggests(ids(ContentCategories.DIALOGUE))
                                .executes(ctx -> start(ctx, null))
                                .then(Commands.argument(ARG_NODE, StringArgumentType.word())
                                        .executes(ctx -> start(ctx, StringArgumentType.getString(ctx, ARG_NODE)))))));
        add(root, TalkboxPermission.COMMAND_TEST, Commands.literal("test")
                .then(Commands.argument(ARG_NPC, ResourceLocationArgument.id()).suggests(ids(ContentCategories.NPC))
                        .executes(ctx -> test(ctx, null))
                        .then(Commands.argument(ARG_NODE, StringArgumentType.string())
                                .executes(ctx -> test(ctx, StringArgumentType.getString(ctx, ARG_NODE))))));
        add(root, TalkboxPermission.COMMAND_SUMMON, SummonCommand.build(buildContext));
        add(root, TalkboxPermission.COMMAND_BIND, Commands.literal("bind")
                .then(Commands.argument(ARG_ENTITY, EntityArgument.entity())
                        .then(Commands.argument(ARG_NPC, ResourceLocationArgument.id()).suggests(ids(ContentCategories.NPC))
                                .executes(TalkboxCommands::bind))));
        add(root, TalkboxPermission.COMMAND_UNBIND, Commands.literal("unbind")
                .then(Commands.argument(ARG_ENTITY, EntityArgument.entity()).executes(TalkboxCommands::unbind)));
        add(root, TalkboxPermission.COMMAND_WAND, Commands.literal("wand")
                .executes(TalkboxCommands::plainWand)
                .then(Commands.argument(ARG_NPC, ResourceLocationArgument.id()).suggests(ids(ContentCategories.NPC))
                        .executes(TalkboxCommands::wand)));
        add(root, TalkboxPermission.COMMAND_WAND, Commands.literal("ship")
                .executes(TalkboxCommands::ship)
                .then(Commands.literal("name").then(Commands.argument(ARG_NODE, StringArgumentType.string())
                        .executes(ctx -> nameShip(ctx, StringArgumentType.getString(ctx, ARG_NODE)))))
                .then(Commands.literal("assemble").then(Commands.argument(ARG_NODE, StringArgumentType.string())
                        .executes(ctx -> assembleShip(ctx, StringArgumentType.getString(ctx, ARG_NODE), null))
                        .then(Commands.argument(ARG_PIECE, StringArgumentType.greedyString())
                                .executes(ctx -> assembleShip(ctx, StringArgumentType.getString(ctx, ARG_NODE),
                                        StringArgumentType.getString(ctx, ARG_PIECE))))))
                .then(Commands.literal("moor").executes(ctx -> moorShip(ctx, true)))
                .then(Commands.literal("unmoor").executes(ctx -> moorShip(ctx, false))));
        add(root, TalkboxPermission.COMMAND_MEMORY, Commands.literal("memory")
                .then(PlayerTargets.argument()
                        .executes(ctx -> memory(ctx, false, false, false))
                        .then(Commands.literal("reset").executes(ctx -> memory(ctx, false, true, false))
                                .then(Commands.literal(CONFIRM).executes(ctx -> memory(ctx, false, true, true))))
                        .then(Commands.argument(ARG_NPC, ResourceLocationArgument.id()).suggests(ids(ContentCategories.NPC))
                                .executes(ctx -> memory(ctx, true, false, false))
                                .then(Commands.literal("reset").executes(ctx -> memory(ctx, true, true, false))
                                        .then(Commands.literal(CONFIRM).executes(ctx -> memory(ctx, true, true, true)))))));
        add(root, TalkboxPermission.COMMAND_QUEST, Commands.literal("quest")
                .then(PlayerTargets.argument()
                        .then(Commands.argument(ARG_QUEST, ResourceLocationArgument.id()).suggests(ids(ContentCategories.QUEST))
                                .executes(ctx -> quest(ctx, null))
                                .then(Commands.argument(ARG_ACTION, StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Talkbox.isInitialized()
                                                ? Talkbox.runtime().hooks().questActions() : List.of(), builder))
                                        .executes(ctx -> quest(ctx, StringArgumentType.getString(ctx, ARG_ACTION)))))));
        add(root, TalkboxPermission.EDITOR, Commands.literal("edit")
                .executes(ctx -> edit(ctx, null, null))
                .then(Commands.argument(ARG_DIALOGUE, ResourceLocationArgument.id()).suggests(ids(ContentCategories.DIALOGUE))
                        .then(Commands.argument(ARG_NODE, StringArgumentType.string())
                                .executes(ctx -> edit(ctx, id(ctx, ARG_DIALOGUE), StringArgumentType.getString(ctx, ARG_NODE))))));
        root.then(Commands.literal("editor").requires(TalkboxCommands::isOwner).executes(TalkboxCommands::editorPage));
        add(root, TalkboxPermission.COMMAND_DEBUG, Commands.literal("debug")
                .executes(ctx -> debug(ctx, null))
                .then(Commands.literal("on").executes(ctx -> debug(ctx, Boolean.TRUE)))
                .then(Commands.literal("off").executes(ctx -> debug(ctx, Boolean.FALSE))));
        add(root, TalkboxPermission.COMMAND_PREVIEW, Commands.literal("preview")
                .then(Commands.argument(ARG_MARKUP, StringArgumentType.greedyString())
                        .executes(ctx -> forward(ctx, hooks -> hooks.preview(Feedback.actor(ctx.getSource()),
                                StringArgumentType.getString(ctx, ARG_MARKUP))))));
        add(root, TalkboxPermission.COMMAND_PREVIEW, AnimationCommands.gesture());
        add(root, TalkboxPermission.COMMAND_PREVIEW, AnimationCommands.emote());
        add(root, TalkboxPermission.COMMAND_SEQUENCE, StoryCommands.sequence());
        add(root, TalkboxPermission.COMMAND_BARK, StoryCommands.bark());
        add(root, TalkboxPermission.COMMAND_EVENT, StoryCommands.event());
        add(root, TalkboxPermission.COMMAND_TRADES, StoryCommands.trades());
        add(root, TalkboxPermission.COMMAND_RESUME, StoryCommands.resume());
        add(root, TalkboxPermission.COMMAND_BEHAVIOR, StoryCommands.behavior());
        add(root, TalkboxPermission.COMMAND_RESPAWN, StoryCommands.respawn());
        add(root, TalkboxPermission.COMMAND_TRIGGERS, StoryCommands.triggers());
        add(root, TalkboxPermission.COMMAND_REGIONS, StoryCommands.regions());
        add(root, TalkboxPermission.COMMAND_BATTLE, BattleCommands.battle());
        add(root, TalkboxPermission.COMMAND_BUILD, BuildCommands.build());
        add(root, TalkboxPermission.COMMAND_RELATIONSHIP, RelationshipCommands.relationship());
        add(root, TalkboxPermission.COMMAND_REPUTATION, RelationshipCommands.reputation());
        add(root, TalkboxPermission.COMMAND_DEV, AuthoringCommands.dev());
        add(root, TalkboxPermission.COMMAND_EXPORT, AuthoringCommands.export());
        add(root, TalkboxPermission.COMMAND_STATS, AuthoringCommands.stats());
        dispatcher.register(root);
    }

    private static void add(LiteralArgumentBuilder<CommandSourceStack> root, TalkboxPermission permission,
            LiteralArgumentBuilder<CommandSourceStack> command) {
        root.then(command.requires(source -> TalkboxPermissions.has(source, permission)));
    }

    static SuggestionProvider<CommandSourceStack> ids(String category) {
        return (ctx, builder) -> {
            Collection<TbId> known = Talkbox.isInitialized() ? Talkbox.runtime().hooks().knownIds(category) : List.of();
            return SharedSuggestionProvider.suggestResource(known.stream().map(McIds::toLocation), builder);
        };
    }

    static TbId id(CommandContext<CommandSourceStack> ctx, String name) {
        return McIds.fromLocation(ResourceLocationArgument.getId(ctx, name));
    }

    static int forward(CommandContext<CommandSourceStack> ctx, Function<ServerHooks, CommandFeedback> call) {
        TalkboxRuntime runtime = Talkbox.runtime();
        CommandFeedback[] result = new CommandFeedback[1];
        runtime.safely("command", hooks -> result[0] = call.apply(hooks));
        return Feedback.send(ctx.getSource(), result[0] == null ? CommandFeedback.error(NO_FEEDBACK) : result[0]);
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        TalkboxRuntime runtime = Talkbox.runtime();
        runtime.contentReloaded(TalkboxContentReloader.collect(ctx.getSource().getServer().getResourceManager()));
        CommandActor actor = Feedback.actor(ctx.getSource());
        return forward(ctx, hooks -> hooks.reload(actor));
    }

    private static int start(CommandContext<CommandSourceStack> ctx, String node) throws CommandSyntaxException {
        List<UUID> targets = EntityArgument.getPlayers(ctx, ARG_TARGETS).stream().map(Entity::getUUID).toList();
        TbId dialogue = id(ctx, ARG_DIALOGUE);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return forward(ctx, hooks -> hooks.start(actor, targets, dialogue, node));
    }

    private static int test(CommandContext<CommandSourceStack> ctx, String node) throws CommandSyntaxException {
        UUID player = ctx.getSource().getPlayerOrException().getUUID();
        TbId npc = id(ctx, ARG_NPC);
        return forward(ctx, hooks -> hooks.test(player, npc, node));
    }

    private static int edit(CommandContext<CommandSourceStack> ctx, TbId dialogue, String node) throws CommandSyntaxException {
        UUID player = ctx.getSource().getPlayerOrException().getUUID();
        return forward(ctx, hooks -> hooks.edit(player, dialogue, node));
    }

    private static boolean isOwner(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player != null && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    private static int editorPage(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID player = ctx.getSource().getPlayerOrException().getUUID();
        return forward(ctx, hooks -> hooks.editorPage(player));
    }

    private static int bind(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, ARG_ENTITY);
        return Feedback.send(ctx.getSource(), WandActions.bind(Talkbox.runtime(), entity, id(ctx, ARG_NPC)));
    }

    private static int unbind(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, ARG_ENTITY);
        return Feedback.send(ctx.getSource(), WandActions.unbind(Talkbox.runtime(), entity));
    }

    private static int ship(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        Optional<AbilityHooks.Ships> ships = AbilityHooks.ships();
        if (ships.isEmpty()) {
            return Feedback.send(source, new CommandFeedback(false, List.of("Ships need Create Aeronautics.")));
        }
        List<String> lines = ships.get().describe(source.getLevel(), source.getPosition());
        return Feedback.send(source, new CommandFeedback(!lines.isEmpty(), lines.isEmpty() ? List.of("You are not on a ship.") : lines));
    }

    private static int nameShip(CommandContext<CommandSourceStack> ctx, String name) {
        CommandSourceStack source = ctx.getSource();
        boolean named = AbilityHooks.ships().map(ships -> ships.rename(source.getLevel(), source.getPosition(), name)).orElse(false);
        return Feedback.send(source, new CommandFeedback(named, List.of(named ? "This ship is now called " + name + "." : "You are not on a ship.")));
    }

    private static int moorShip(CommandContext<CommandSourceStack> ctx, boolean moored) {
        CommandSourceStack source = ctx.getSource();
        boolean done = AbilityHooks.ships().map(ships -> ships.moor(source.getLevel(), source.getPosition(), moored)).orElse(false);
        return Feedback.send(source, new CommandFeedback(done, List.of(!done ? "You are not on a ship."
                : moored ? "This ship is moored and holds still here." : "This ship is no longer moored.")));
    }

    private static int assembleShip(CommandContext<CommandSourceStack> ctx, String name, String piece) {
        CommandSourceStack source = ctx.getSource();
        AbilityHooks.Assembly result = AbilityStage.assembleShip(source.getLevel(), BlockPos.containing(source.getPosition()), piece, name);
        return Feedback.send(source, new CommandFeedback(result.done(), List.of(result.message())));
    }

    private static int plainWand(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        giveWand(ctx.getSource().getPlayerOrException(), null);
        return Feedback.send(ctx.getSource(), CommandFeedback.ok("Gave a Talkbox Wand. Right-click an entity or block to choose its NPC"));
    }

    private static void giveWand(ServerPlayer player, TbId npcOrNull) {
        ItemStack wand = TalkboxWandItem.withPreset(npcOrNull);
        if (!player.getInventory().add(wand)) {
            player.drop(wand, false);
        }
    }

    private static int wand(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TbId npc = id(ctx, ARG_NPC);
        giveWand(player, npc);
        String warning = WandActions.unknownWarning(Talkbox.runtime(), npc).orElse(null);
        CommandFeedback feedback = warning == null
                ? CommandFeedback.ok("Gave a Talkbox Wand for " + npc)
                : CommandFeedback.ok("Gave a Talkbox Wand for " + npc, warning);
        return Feedback.send(ctx.getSource(), feedback);
    }

    private static int memory(CommandContext<CommandSourceStack> ctx, boolean withNpc, boolean reset, boolean confirmed)
            throws CommandSyntaxException {
        List<Target> players = PlayerTargets.known(ctx);
        if (reset && CommandTargets.needsConfirmation(players.size(), confirmed)) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error(CommandTargets.confirmation("Resetting memory", players.size(), ctx.getInput())));
        }
        TbId npc = withNpc ? id(ctx, ARG_NPC) : null;
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.memory(actor, player, npc, reset));
    }

    private static int quest(CommandContext<CommandSourceStack> ctx, String action) throws CommandSyntaxException {
        List<Target> players = PlayerTargets.known(ctx);
        TbId quest = id(ctx, ARG_QUEST);
        CommandActor actor = Feedback.actor(ctx.getSource());
        return PlayerTargets.each(ctx, players, (hooks, player) -> hooks.quest(actor, player, quest, action));
    }

    private static int debug(CommandContext<CommandSourceStack> ctx, Boolean enabled) {
        CommandActor actor = Feedback.actor(ctx.getSource());
        return forward(ctx, hooks -> hooks.debug(actor, enabled));
    }
}
