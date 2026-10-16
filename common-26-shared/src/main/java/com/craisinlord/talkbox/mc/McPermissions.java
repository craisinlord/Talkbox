package com.craisinlord.talkbox.mc;

import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;

public final class McPermissions {
    private static final int MIN_LEVEL = 0;
    private static final int MAX_LEVEL = 4;

    private McPermissions() {}

    public static boolean has(PermissionSet permissions, int level) {
        return permissions.hasPermission(new Permission.HasCommandLevel(level(level)));
    }

    public static PermissionLevel level(int level) {
        return PermissionLevel.byId(Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level)));
    }

    public static PermissionSet forLevel(int level) {
        return LevelBasedPermissionSet.forLevel(level(level));
    }

    public static int levelOf(PermissionSet permissions) {
        if (permissions instanceof LevelBasedPermissionSet levelBased) {
            return levelBased.level().id();
        }
        for (int level = MAX_LEVEL; level > MIN_LEVEL; level--) {
            if (has(permissions, level)) {
                return level;
            }
        }
        return MIN_LEVEL;
    }
}
