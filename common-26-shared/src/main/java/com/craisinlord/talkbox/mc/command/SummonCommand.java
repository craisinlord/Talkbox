package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.mc.interact.Feedback;
import com.craisinlord.talkbox.mc.interact.WandActions;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SummonCommand {
    private SummonCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> build(CommandBuildContext buildContext) {
        return Commands.literal("summon")
                .then(Commands.argument(TalkboxCommands.ARG_NPC, IdentifierArgument.id())
                        .suggests(TalkboxCommands.ids(ContentCategories.NPC))
                        .executes(ctx -> summon(ctx, ctx.getSource().getPosition(), TalkboxObjects.npcEntityType()))
                        .then(Commands.argument(TalkboxCommands.ARG_POS, Vec3Argument.vec3())
                                .executes(ctx -> summon(ctx, Vec3Argument.getVec3(ctx, TalkboxCommands.ARG_POS), TalkboxObjects.npcEntityType()))
                                .then(Commands.argument(TalkboxCommands.ARG_ENTITY_TYPE, ResourceArgument.resource(buildContext, Registries.ENTITY_TYPE))
                                        .executes(ctx -> summon(ctx, Vec3Argument.getVec3(ctx, TalkboxCommands.ARG_POS),
                                                ResourceArgument.getSummonableEntityType(ctx, TalkboxCommands.ARG_ENTITY_TYPE).value())))));
    }

    private static int summon(CommandContext<CommandSourceStack> ctx, Vec3 pos, EntityType<?> type) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        return Feedback.send(source, spawn(source.getLevel(), pos, source.getRotation().y, type, TalkboxCommands.id(ctx, TalkboxCommands.ARG_NPC)));
    }

    public static CommandFeedback spawn(ServerLevel level, Vec3 pos, float yaw, EntityType<?> type, TbId npc) {
        BlockPos blockPos = BlockPos.containing(pos);
        if (!Level.isInSpawnableBounds(blockPos)) {
            return CommandFeedback.error("Position is outside the world");
        }
        Entity entity = type.create(level, EntitySpawnReason.COMMAND);
        if (!(entity instanceof LivingEntity)) {
            if (entity != null) {
                entity.discard();
            }
            return CommandFeedback.error("Only living entities can be NPCs");
        }
        entity.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        entity.setYBodyRot(entity.getYRot());
        entity.setYHeadRot(entity.getYRot());
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPos), EntitySpawnReason.COMMAND, null);
            mob.setPersistenceRequired();
        }
        if (!level.tryAddFreshEntityWithPassengers(entity)) {
            return CommandFeedback.error("Could not spawn the NPC (duplicate UUID?)");
        }
        CommandFeedback bound = WandActions.bind(Talkbox.runtime(), entity, npc);
        return new CommandFeedback(true, prepend("Summoned " + WandActions.describe(entity) + " at " + blockPos.toShortString(), bound));
    }

    private static List<String> prepend(String first, CommandFeedback rest) {
        List<String> lines = new ArrayList<>();
        lines.add(first);
        lines.addAll(rest.lines());
        return lines;
    }

}
