package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.mc.TalkboxPermissions;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

final class NeoForgePermissions {
    private static final Map<TalkboxPermission, PermissionNode<Boolean>> NODES = new EnumMap<>(TalkboxPermission.class);

    static {
        for (TalkboxPermission permission : TalkboxPermission.values()) {
            NODES.put(permission, create(permission));
        }
    }

    private NeoForgePermissions() {}

    static void gather(PermissionGatherEvent.Nodes event) {
        NODES.values().forEach(node -> event.addNodes(node));
    }

    static Boolean check(ServerPlayer player, TalkboxPermission permission) {
        PermissionNode<Boolean> node = NODES.get(permission);
        return PermissionAPI.getRegisteredNodes().contains(node) ? PermissionAPI.getPermission(player, node) : null;
    }

    private static PermissionNode<Boolean> create(TalkboxPermission permission) {
        PermissionNode<Boolean> node = new PermissionNode<>(TalkboxPermission.NAMESPACE, permission.path(), PermissionTypes.BOOLEAN,
                (player, uuid, context) -> player != null && TalkboxPermissions.hasLevel(player, permission));
        node.setInformation(Component.literal(permission.node()), Component.literal(permission.description()));
        return node;
    }
}
