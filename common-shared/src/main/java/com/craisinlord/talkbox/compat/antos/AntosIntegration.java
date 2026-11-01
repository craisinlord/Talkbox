package com.craisinlord.talkbox.compat.antos;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.integration.ExternalQuests;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.server.level.ServerPlayer;

public final class AntosIntegration implements Integration {
    static final TbId TALK_TO_NPC = TbId.talkbox("talk_to_npc");
    static final TbId DIALOGUE_NODE = TbId.talkbox("dialogue_node");

    @Override
    public void register(TbLog log) throws Exception {
        AntosBridge bridge = new AntosBridge();
        bridge.registerObjective(TALK_TO_NPC);
        bridge.registerObjective(DIALOGUE_NODE);
        CurrencyRegistry.GLOBAL.register(new AntosCurrency(bridge, log));
        ExternalQuests.GLOBAL.register(new AntosQuestSystem(bridge));
        TalkboxEvents.GLOBAL.register(new Objectives(bridge, log));
    }

    static TbId nodeTarget(TbId dialogue, String node) {
        if (node == null || node.isBlank()) {
            return null;
        }
        StringBuilder path = new StringBuilder(dialogue.path()).append('/');
        for (char c : node.trim().toLowerCase(Locale.ROOT).toCharArray()) {
            boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/';
            path.append(valid ? c : '_');
        }
        return TbId.tryParse(dialogue.namespace() + ":" + path, dialogue.namespace());
    }

    private static final class Objectives implements TalkboxListener {
        private final AntosBridge bridge;
        private final TbLog log;
        private final AtomicBoolean warned = new AtomicBoolean();

        Objectives(AntosBridge bridge, TbLog log) {
            this.bridge = Objects.requireNonNull(bridge, "bridge");
            this.log = Objects.requireNonNull(log, "log");
        }

        @Override
        public void conversationStarted(ConversationStartedEvent event) {
            ConversationInfo conversation = event.conversation();
            conversation.npcId().ifPresent(npc -> record(conversation, TALK_TO_NPC, npc));
        }

        @Override
        public void nodeReached(NodeReachedEvent event) {
            ConversationInfo conversation = event.conversation();
            String node = event.node();
            conversation.dialogueId().map(dialogue -> nodeTarget(dialogue, node))
                    .ifPresent(target -> record(conversation, DIALOGUE_NODE, target));
        }

        private void record(ConversationInfo conversation, TbId type, TbId target) {
            try {
                Optional<McServerPlatform> platform = AntosBridge.platform();
                ServerPlayer player = platform.map(found -> found.player(conversation.player())).orElse(null);
                if (player == null) {
                    return;
                }
                Object account = bridge.account(platform.get().server(), conversation.player(), player);
                if (account == null) {
                    return;
                }
                bridge.recordCustomEvent(player, bridge.workspace(player, account), type, target, 1);
            } catch (RuntimeException e) {
                if (warned.compareAndSet(false, true)) {
                    log.error("Talkbox could not record an AntOS task objective " + type, e);
                }
            }
        }
    }
}
