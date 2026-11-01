package com.craisinlord.talkbox.fabric.compat;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.level.ServerPlayer;

public final class LuckoPermissions {
    public static final String MOD_ID = "fabric-permissions-api-v0";

    private LuckoPermissions() {}

    public static Boolean check(ServerPlayer player, TalkboxPermission permission) {
        return Permissions.getPermissionValue(player, permission.node()).getBoxed();
    }
}
