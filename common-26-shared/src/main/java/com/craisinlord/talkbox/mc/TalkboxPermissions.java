package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.permission.PermissionDecision;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

public final class TalkboxPermissions {
    private static boolean failureLogged;

    private TalkboxPermissions() {}

    public static boolean has(ServerPlayer player, TalkboxPermission permission) {
        return PermissionDecision.forPlayer(hasLevel(player, permission), () -> ask(player, permission));
    }

    public static boolean hasLevel(ServerPlayer player, TalkboxPermission permission) {
        return McPermissions.has(player.permissions(), permission.defaultLevel(Talkbox.runtime().config()));
    }

    public static boolean has(CommandSourceStack source, TalkboxPermission permission) {
        int level = permission.defaultLevel(Talkbox.runtime().config());
        boolean sourceHasLevel = McPermissions.has(source.permissions(), level);
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return sourceHasLevel;
        }
        return PermissionDecision.forSource(sourceHasLevel, hasLevel(player, permission), () -> ask(player, permission));
    }

    public static boolean hasAnyCommand(CommandSourceStack source) {
        for (TalkboxPermission permission : TalkboxPermission.commands()) {
            if (has(source, permission)) {
                return true;
            }
        }
        return has(source, TalkboxPermission.EDITOR);
    }

    private static Boolean ask(ServerPlayer player, TalkboxPermission permission) {
        TalkboxRuntime runtime = Talkbox.runtime();
        try {
            return runtime.loader().permission(player, permission);
        } catch (RuntimeException | LinkageError e) {
            if (!failureLogged) {
                failureLogged = true;
                runtime.log().error("The permission mod failed to check " + permission.node() + "; falling back to operator levels", e);
            }
            return null;
        }
    }
}
