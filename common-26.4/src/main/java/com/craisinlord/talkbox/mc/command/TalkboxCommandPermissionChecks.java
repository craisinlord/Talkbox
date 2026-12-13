package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import java.util.function.Predicate;

final class TalkboxCommandPermissionChecks {
    private TalkboxCommandPermissionChecks() {}

    static Predicate<CommandSourceStack> require(TalkboxPermission permission) {
        return Commands.hasPermission(switch (permission.defaultLevel(Talkbox.runtime().config())) {
            case 0 -> CommandPermissionLevels.LEVEL_ALL;
            case 1 -> CommandPermissionLevels.LEVEL_MODERATORS;
            case 2 -> CommandPermissionLevels.LEVEL_GAMEMASTERS;
            case 3 -> CommandPermissionLevels.LEVEL_ADMINS;
            default -> CommandPermissionLevels.LEVEL_OWNERS;
        });
    }
}
