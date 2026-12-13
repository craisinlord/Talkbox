package com.craisinlord.talkbox.fabric.compat;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class LuckoPermissions {
    public static final String MOD_ID = "fabric-permissions-api-v0";

    private LuckoPermissions() {}

    public static Boolean check(ServerPlayer player, TalkboxPermission permission) {
        try {
            Class<?> permissions = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            Object value = permissions.getMethod("getPermissionValue", Entity.class, String.class)
                    .invoke(null, player, permission.node());
            return (Boolean) value.getClass().getMethod("getBoxed").invoke(value);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not query the Fabric permissions API", exception);
        }
    }
}
