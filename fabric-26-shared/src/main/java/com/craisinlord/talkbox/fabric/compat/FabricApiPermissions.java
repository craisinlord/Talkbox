package com.craisinlord.talkbox.fabric.compat;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.minecraft.server.level.ServerPlayer;

public final class FabricApiPermissions {
    public static final String MOD_ID = "fabric-permission-api-v1";

    private FabricApiPermissions() {}

    public static Boolean check(ServerPlayer player, TalkboxPermission permission) {
        return ((PermissionContextOwner) player).checkPermission(PermissionNode.of(TalkboxPermission.NAMESPACE, permission.path()));
    }
}
