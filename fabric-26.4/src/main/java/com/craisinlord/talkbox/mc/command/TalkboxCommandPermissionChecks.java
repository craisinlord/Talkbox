package com.craisinlord.talkbox.mc.command;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;

final class TalkboxCommandPermissionChecks {
    private TalkboxCommandPermissionChecks() {}

    static Predicate<CommandSourceStack> require(TalkboxPermission permission) {
        Identifier node = Identifier.fromNamespaceAndPath(TalkboxPermission.NAMESPACE, permission.path());
        PermissionLevel fallback = PermissionLevel.byId(permission.defaultLevel(Talkbox.runtime().config()));
        return PermissionPredicates.require(node, fallback);
    }
}
