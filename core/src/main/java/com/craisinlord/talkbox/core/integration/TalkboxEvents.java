package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.event.AffinityChangedEvent;
import com.craisinlord.talkbox.core.api.event.BarkShownEvent;
import com.craisinlord.talkbox.core.api.event.ChoiceMadeEvent;
import com.craisinlord.talkbox.core.api.event.ConversationEndedEvent;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.GiftGivenEvent;
import com.craisinlord.talkbox.core.api.event.ItemsReceivedEvent;
import com.craisinlord.talkbox.core.api.event.LineShownEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.api.event.NpcAttackEvent;
import com.craisinlord.talkbox.core.api.event.QuestChangedEvent;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.api.event.ReputationChangedEvent;
import com.craisinlord.talkbox.core.api.event.SequenceEndKind;
import com.craisinlord.talkbox.core.api.event.SequenceEndedEvent;
import com.craisinlord.talkbox.core.api.event.SequenceStartedEvent;
import com.craisinlord.talkbox.core.api.event.TriggerFiredEvent;
import com.craisinlord.talkbox.core.api.event.VariableChangedEvent;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class TalkboxEvents {
    public static final TalkboxEvents GLOBAL = new TalkboxEvents();

    private final List<TalkboxListener> listeners = new CopyOnWriteArrayList<>();
    private volatile TbLog log = TbLog.SILENT;

    public void register(TalkboxListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void unregister(TalkboxListener listener) {
        listeners.remove(listener);
    }

    public boolean hasListeners() {
        return !listeners.isEmpty();
    }

    public void setLog(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    public void conversationStarted(ConversationInfo conversation) {
        if (!listeners.isEmpty()) {
            ConversationStartedEvent event = new EventObjects.ConversationStarted(conversation);
            fire("conversationStarted", listener -> listener.conversationStarted(event));
        }
    }

    public void nodeReached(ConversationInfo conversation, String node) {
        if (!listeners.isEmpty()) {
            NodeReachedEvent event = new EventObjects.NodeReached(conversation, node);
            fire("nodeReached", listener -> listener.nodeReached(event));
        }
    }

    public void lineShown(ConversationInfo conversation, String line, TbId speaker) {
        if (!listeners.isEmpty()) {
            LineShownEvent event = new EventObjects.LineShown(conversation, line, Optional.ofNullable(speaker));
            fire("lineShown", listener -> listener.lineShown(event));
        }
    }

    public void choiceMade(ConversationInfo conversation, String choice) {
        if (!listeners.isEmpty()) {
            ChoiceMadeEvent event = new EventObjects.ChoiceMade(conversation, choice);
            fire("choiceMade", listener -> listener.choiceMade(event));
        }
    }

    public void conversationEnded(ConversationInfo conversation, String reason) {
        if (!listeners.isEmpty()) {
            ConversationEndedEvent event = new EventObjects.ConversationEnded(conversation, reason);
            fire("conversationEnded", listener -> listener.conversationEnded(event));
        }
    }

    public void questChanged(UUID player, TbId quest, QuestChangeKind kind) {
        if (!listeners.isEmpty()) {
            QuestChangedEvent event = new EventObjects.QuestChanged(player, quest, kind);
            fire("questChanged", listener -> listener.questChanged(event));
        }
    }

    public void variableChanged(UUID player, TbId npc, String variable, Value old, Value now) {
        if (!listeners.isEmpty()) {
            VariableChangedEvent event = new EventObjects.VariableChanged(Optional.ofNullable(player), Optional.ofNullable(npc), variable, Optional.ofNullable(old), Optional.ofNullable(now));
            fire("variableChanged", listener -> listener.variableChanged(event));
        }
    }

    public void itemsReceived(UUID player, List<ReceivedItem> items) {
        if (!listeners.isEmpty()) {
            ItemsReceivedEvent event = new EventObjects.ItemsReceived(player, items);
            fire("itemsReceived", listener -> listener.itemsReceived(event));
        }
    }

    public void triggerFired(UUID player, TbId set, String trigger) {
        if (!listeners.isEmpty()) {
            TriggerFiredEvent event = new EventObjects.TriggerFired(player, set, trigger);
            fire("triggerFired", listener -> listener.triggerFired(event));
        }
    }

    public void affinityChanged(UUID player, TbId npc, double old, double now, String oldTier, String newTier) {
        if (!listeners.isEmpty()) {
            AffinityChangedEvent event = new EventObjects.AffinityChanged(player, npc, old, now, Optional.ofNullable(oldTier), Optional.ofNullable(newTier));
            fire("affinityChanged", listener -> listener.affinityChanged(event));
        }
    }

    public void reputationChanged(UUID player, TbId faction, double old, double now, String oldTier, String newTier) {
        if (!listeners.isEmpty()) {
            ReputationChangedEvent event = new EventObjects.ReputationChanged(player, faction, old, now, Optional.ofNullable(oldTier), Optional.ofNullable(newTier));
            fire("reputationChanged", listener -> listener.reputationChanged(event));
        }
    }

    public void giftGiven(UUID player, TbId npc, TbId item, String category) {
        if (!listeners.isEmpty()) {
            GiftGivenEvent event = new EventObjects.GiftGiven(player, npc, item, Optional.ofNullable(category));
            fire("giftGiven", listener -> listener.giftGiven(event));
        }
    }

    public void barkShown(UUID player, TbId npc, TbId set, String bark, List<UUID> viewers) {
        if (!listeners.isEmpty()) {
            BarkShownEvent event = new EventObjects.BarkShown(player, npc, set, bark, viewers);
            fire("barkShown", listener -> listener.barkShown(event));
        }
    }

    public void sequenceStarted(UUID player, UUID run, TbId sequence) {
        if (!listeners.isEmpty()) {
            SequenceStartedEvent event = new EventObjects.SequenceStarted(player, run, sequence);
            fire("sequenceStarted", listener -> listener.sequenceStarted(event));
        }
    }

    public void sequenceEnded(UUID player, UUID run, TbId sequence, SequenceEndKind kind) {
        if (!listeners.isEmpty()) {
            SequenceEndedEvent event = new EventObjects.SequenceEnded(player, run, sequence, kind);
            fire("sequenceEnded", listener -> listener.sequenceEnded(event));
        }
    }

    public boolean npcAttack(TbId event, TbId npc, UUID attacker, UUID target, TbId targetType, String role, String side, UUID leader, TbId battle) {
        if (listeners.isEmpty()) {
            return false;
        }
        NpcAttackEvent attack = new EventObjects.NpcAttack(event, npc, attacker, target, targetType, role, side, leader, battle);
        fire("npcAttack", listener -> listener.npcAttack(attack));
        return attack.handled();
    }

    private void fire(String event, Consumer<TalkboxListener> call) {
        for (TalkboxListener listener : listeners) {
            try {
                call.accept(listener);
            } catch (RuntimeException | LinkageError e) {
                log.error("Talkbox event listener " + listener.getClass().getName() + " failed on " + event, e);
            }
        }
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot(TalkboxEvents target) {
            List<TalkboxListener> saved = List.copyOf(target.listeners);
            TbLog savedLog = target.log;
            return () -> {
                target.listeners.clear();
                target.listeners.addAll(saved);
                target.log = savedLog;
            };
        }
    }
}
