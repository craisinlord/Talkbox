package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.event.AffinityChangedEvent;
import com.craisinlord.talkbox.core.api.event.BarkShownEvent;
import com.craisinlord.talkbox.core.api.event.ChoiceMadeEvent;
import com.craisinlord.talkbox.core.api.event.ConversationEndedEvent;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.GiftGivenEvent;
import com.craisinlord.talkbox.core.api.event.ItemsReceivedEvent;
import com.craisinlord.talkbox.core.api.event.LineShownEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.api.event.NpcAttackEvent;
import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.api.event.QuestChangedEvent;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.api.event.ReputationChangedEvent;
import com.craisinlord.talkbox.core.api.event.SequenceEndKind;
import com.craisinlord.talkbox.core.api.event.SequenceEndedEvent;
import com.craisinlord.talkbox.core.api.event.SequenceStartedEvent;
import com.craisinlord.talkbox.core.api.event.TriggerFiredEvent;
import com.craisinlord.talkbox.core.api.event.VariableChangedEvent;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class EventObjects {
    private EventObjects() {}

    record ConversationStarted(ConversationInfo conversation) implements ConversationStartedEvent {}

    record BarkShown(UUID player, TbId npc, TbId set, String bark, List<UUID> viewers) implements BarkShownEvent {
        BarkShown {
            viewers = List.copyOf(viewers);
        }
    }

    record SequenceStarted(UUID player, UUID run, TbId sequence) implements SequenceStartedEvent {}

    static final class NpcAttack implements NpcAttackEvent {
        private final TbId event;
        private final TbId npc;
        private final UUID attacker;
        private final UUID target;
        private final TbId targetType;
        private final String role;
        private final String side;
        private final UUID leader;
        private final TbId battle;
        private volatile boolean handled;

        NpcAttack(TbId event, TbId npc, UUID attacker, UUID target, TbId targetType, String role, String side, UUID leader, TbId battle) {
            this.event = event;
            this.npc = npc;
            this.attacker = attacker;
            this.target = target;
            this.targetType = targetType;
            this.role = role;
            this.side = side;
            this.leader = leader;
            this.battle = battle;
        }

        @Override
        public TbId event() {
            return event;
        }

        @Override
        public TbId npc() {
            return npc;
        }

        @Override
        public UUID attacker() {
            return attacker;
        }

        @Override
        public UUID target() {
            return target;
        }

        @Override
        public TbId targetType() {
            return targetType;
        }

        @Override
        public String role() {
            return role;
        }

        @Override
        public String side() {
            return side;
        }

        @Override
        public Optional<UUID> leader() {
            return Optional.ofNullable(leader);
        }

        @Override
        public Optional<TbId> battle() {
            return Optional.ofNullable(battle);
        }

        @Override
        public boolean handled() {
            return handled;
        }

        @Override
        public void handle() {
            handled = true;
        }
    }

    record SequenceEnded(UUID player, UUID run, TbId sequence, SequenceEndKind kind) implements SequenceEndedEvent {}

    record NodeReached(ConversationInfo conversation, String node) implements NodeReachedEvent {}

    record LineShown(ConversationInfo conversation, String line, Optional<TbId> speaker) implements LineShownEvent {}

    record ChoiceMade(ConversationInfo conversation, String choice) implements ChoiceMadeEvent {}

    record ConversationEnded(ConversationInfo conversation, String reason) implements ConversationEndedEvent {}

    record QuestChanged(UUID player, TbId quest, QuestChangeKind kind) implements QuestChangedEvent {}

    record VariableChanged(Optional<UUID> player, Optional<TbId> npc, String variable, Optional<Value> before, Optional<Value> now) implements VariableChangedEvent {}

    record ItemsReceived(UUID player, List<ReceivedItem> items) implements ItemsReceivedEvent {
        ItemsReceived {
            items = List.copyOf(items);
        }
    }

    record TriggerFired(UUID player, TbId set, String trigger) implements TriggerFiredEvent {}

    record AffinityChanged(UUID player, TbId npc, double before, double now, Optional<String> tierBefore, Optional<String> tierNow) implements AffinityChangedEvent {}

    record ReputationChanged(UUID player, TbId faction, double before, double now, Optional<String> tierBefore, Optional<String> tierNow) implements ReputationChangedEvent {}

    record GiftGiven(UUID player, TbId npc, TbId item, Optional<String> category) implements GiftGivenEvent {}
}
