package com.craisinlord.talkbox.mc.interact;

import com.craisinlord.talkbox.mc.McPermissions;
import com.craisinlord.talkbox.core.server.hooks.CommandActor;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.mc.text.McText;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class Feedback {
    private static final int CONSOLE_PERMISSION_LEVEL = 4;

    private Feedback() {}

    public static void send(ServerPlayer player, CommandFeedback feedback) {
        for (String line : feedback.lines()) {
            player.sendSystemMessage(McText.line(line, feedback.success()));
        }
    }

    public static int send(CommandSourceStack source, CommandFeedback feedback) {
        for (String line : feedback.lines()) {
            if (feedback.success()) {
                source.sendSuccess(() -> McText.line(line, true), false);
            } else {
                source.sendFailure(McText.line(line, false));
            }
        }
        return feedback.success() ? 1 : 0;
    }

    public static CommandActor actor(ServerPlayer player) {
        int level = McPermissions.levelOf(player.permissions());
        return new CommandActor(player.getUUID(), player.getGameProfile().name(), level);
    }

    public static CommandActor actor(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (entity instanceof ServerPlayer player) {
            return actor(player);
        }
        return new CommandActor(null, source.getTextName(), CONSOLE_PERMISSION_LEVEL);
    }
}
