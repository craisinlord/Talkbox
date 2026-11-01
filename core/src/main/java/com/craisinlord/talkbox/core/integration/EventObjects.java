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
