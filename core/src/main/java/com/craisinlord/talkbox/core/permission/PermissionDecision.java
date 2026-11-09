package com.craisinlord.talkbox.core.permission;

import java.util.function.Supplier;

public final class PermissionDecision {
    private PermissionDecision() {}

    public static boolean forPlayer(boolean hasLevel, Supplier<Boolean> manager) {
        Boolean answer = manager.get();
        return answer != null ? answer : hasLevel;
    }

    public static boolean forSource(boolean sourceHasLevel, boolean playerHasLevel, Supplier<Boolean> manager) {
        return sourceHasLevel != playerHasLevel ? sourceHasLevel : forPlayer(sourceHasLevel, manager);
    }
}
