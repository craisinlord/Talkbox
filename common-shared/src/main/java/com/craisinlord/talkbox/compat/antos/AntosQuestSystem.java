package com.craisinlord.talkbox.compat.antos;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.integration.IntegrationLogic;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class AntosQuestSystem implements ExternalQuestSystem {
    private static final String DEFAULT_NAMESPACE = "antos";

    private final AntosBridge bridge;

    AntosQuestSystem(AntosBridge bridge) {
        this.bridge = Objects.requireNonNull(bridge, "bridge");
    }

    @Override
    public String id() {
        return IntegrationLogic.ANTOS;
    }

    @Override
    public String displayName() {
        return "AntOS";
    }

    @Override
    public ExternalQuestState questState(UUID player, String quest) {
        TbId task = parse(quest);
        if (task == null || !bridge.taskExists(task)) {
            return ExternalQuestState.UNKNOWN;
        }
        Optional<McServerPlatform> platform = AntosBridge.platform();
        ServerPlayer target = platform.map(found -> found.player(player)).orElse(null);
        if (target == null) {
            return ExternalQuestState.UNKNOWN;
        }
        Object account = bridge.account(platform.get().server(), player, target);
        if (account == null) {
            return ExternalQuestState.AVAILABLE;
        }
        Object workspace = bridge.sharedWorkspace(target, account, platform.get().server().getTickCount());
        if (bridge.isTaskComplete(target, workspace, task)) {
            return ExternalQuestState.COMPLETED;
        }
        return bridge.isGranted(workspace, task) ? ExternalQuestState.ACTIVE : ExternalQuestState.AVAILABLE;
    }

    @Override
    public boolean perform(UUID player, ExternalQuestOp op) {
        String action;
        if (ExternalQuestOp.GRANT.equals(op.verb())) {
            action = AntosBridge.GRANT_TASK;
        } else if (ExternalQuestOp.UNLOCK.equals(op.verb())) {
            action = AntosBridge.UNLOCK_ARCHIVE;
        } else {
            return false;
        }
        TbId target = parse(op.quest());
        if (target == null) {
            return false;
        }
        Optional<ServerPlayer> online = AntosBridge.player(player);
        if (online.isEmpty()) {
            return false;
        }
        return bridge.applyOrQueueGrant(online.get(), action, target);
    }

    private static TbId parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return TbId.tryParse(text.trim().toLowerCase(Locale.ROOT), DEFAULT_NAMESPACE);
    }
}
