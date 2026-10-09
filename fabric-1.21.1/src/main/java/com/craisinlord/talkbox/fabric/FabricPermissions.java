package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.fabric.compat.LuckoPermissions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

final class FabricPermissions {
    private static final boolean LUCKO = FabricLoader.getInstance().isModLoaded(LuckoPermissions.MOD_ID);

    private FabricPermissions() {}

    static Boolean check(ServerPlayer player, TalkboxPermission permission) {
        return LUCKO ? LuckoPermissions.check(player, permission) : null;
    }
}
