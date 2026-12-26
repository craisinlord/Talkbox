package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.construct.BuildJob;
import com.craisinlord.talkbox.core.construct.BuildRequest;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.server.BuildBridge;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;

final class BuildCommands {
    private static final String BUILD = "build";
    private static final String STRUCTURE = "structure";
    private static final String PIECE = "piece";
    private static final String REPLACES = "replaces";
    private static final String ROTATION = "rotation";

    private BuildCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("build")
                .then(Commands.literal("list").executes(BuildCommands::list))
                .then(Commands.literal("reset").then(Commands.argument(BUILD, ResourceLocationArgument.id()).suggests(started())
                        .executes(ctx -> change(ctx, BuildBridge::reset))))
                .then(Commands.literal("supply").then(Commands.argument(BUILD, ResourceLocationArgument.id()).suggests(started())
                        .executes(ctx -> change(ctx, BuildBridge::supplyAll))))
                .then(Commands.literal("here")
                        .then(Commands.argument(STRUCTURE, ResourceLocationArgument.id()).suggests(templates())
                                .executes(ctx -> here(ctx, 0))
                                .then(Commands.argument(ROTATION, IntegerArgumentType.integer(0, 270))
                                        .executes(ctx -> here(ctx, IntegerArgumentType.getInteger(ctx, ROTATION))))))
                .then(Commands.literal("find").then(Commands.argument(STRUCTURE, ResourceLocationArgument.id()).suggests(templates())
                        .executes(ctx -> start(ctx, null, BuildSite.Find.DEFAULT))))
                .then(Commands.literal(PIECE)
                        .then(Commands.argument(PIECE, ResourceLocationArgument.id()).suggests(templates())
                                .then(Commands.argument(STRUCTURE, ResourceLocationArgument.id()).suggests(templates())
                                        .executes(ctx -> piece(ctx, null))
                                        .then(Commands.argument(REPLACES, ResourceLocationArgument.id()).suggests(templates())
                                                .executes(ctx -> piece(ctx, TalkboxCommands.id(ctx, REPLACES)))))));
    }

    private static SuggestionProvider<CommandSourceStack> templates() {
        return (ctx, builder) -> SharedSuggestionProvider.suggestResource(ctx.getSource().getServer().getStructureManager().listTemplates(), builder);
    }

    private interface Change {
        BuildControl.Outcome apply(BuildBridge builds, TbId id, TbId dimension, Vec3 near);
    }

    private static SuggestionProvider<CommandSourceStack> started() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(builds().map(BuildBridge::jobs).orElse(List.of()).stream()
                .map(job -> job.id().toString()).distinct(), builder);
    }

    private static int change(CommandContext<CommandSourceStack> ctx, Change change) {
        CommandSourceStack source = ctx.getSource();
        Vec3 near = new Vec3(source.getPosition().x, source.getPosition().y, source.getPosition().z);
        BuildControl.Outcome outcome = builds().map(builds -> change.apply(builds, TalkboxCommands.id(ctx, BUILD), McIds.dimension(source.getLevel()),
                near)).orElseGet(() -> new BuildControl.Outcome(false, "Talkbox is not running"));
        return Feedback.send(source, new CommandFeedback(outcome.started(), List.of(outcome.message())));
    }

    private static String describe(BuildJob job) {
        return switch (job.state()) {
            case GATHERING -> "stage " + job.step().id() + " needs " + job.missing().stream().map(need -> need.count() + " " + need.matcher())
                    .collect(Collectors.joining(", "));
            case SEARCHING -> "looking for a free place" + (job.blocked().isEmpty() ? "" : ": " + job.blocked());
            case BUILDING -> job.percent() + "%" + (job.blocked().isEmpty() ? "" : ", waiting: " + job.blocked());
            case UNDOING -> "being taken down";
            default -> "built";
        };
    }

    private static int here(CommandContext<CommandSourceStack> ctx, int rotation) {
        if (rotation % 90 != 0) {
            return Feedback.send(ctx.getSource(), CommandFeedback.error("The rotation must be 0, 90, 180 or 270"));
        }
        BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
        return start(ctx, null, new BuildSite.At(at.getX(), at.getY(), at.getZ(), rotation / 90, null));
    }

    private static int piece(CommandContext<CommandSourceStack> ctx, TbId replaces) {
        return start(ctx, replaces, new BuildSite.Piece(TalkboxCommands.id(ctx, PIECE).toString()));
    }

    private static int start(CommandContext<CommandSourceStack> ctx, TbId replaces, BuildSite site) {
        CommandSourceStack source = ctx.getSource();
        BuildRequest request = new BuildRequest(null, TalkboxCommands.id(ctx, STRUCTURE), replaces, site, BuildRequest.DEFAULT_SPEED, true,
                replaces == null, null);
        BuildRequest wanted = site instanceof BuildSite.Find ? request : request.anywhere();
        Vec3 near = new Vec3(source.getPosition().x, source.getPosition().y, source.getPosition().z);
        BuildControl.Outcome outcome = builds().map(builds -> builds.start(wanted, McIds.dimension(source.getLevel()), near, true))
                .orElseGet(() -> new BuildControl.Outcome(false, "Talkbox is not running"));
        return Feedback.send(source, new CommandFeedback(outcome.started(), List.of(outcome.message())));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<BuildJob> jobs = builds().map(BuildBridge::jobs).orElse(List.of());
        List<String> lines = jobs.isEmpty() ? List.of("Nothing has been built") : jobs.stream().map(job -> job.id() + " at " + job.x() + " "
                + job.y() + " " + job.z() + " in " + job.dimension() + ": "
                + describe(job) + (job.village() == null ? "" : " (" + job.village() + ")")).toList();
        return Feedback.send(ctx.getSource(), new CommandFeedback(true, lines));
    }

    private static Optional<BuildBridge> builds() {
        return RunningServer.get().map(server -> server.builds());
    }
}
