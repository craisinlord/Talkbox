package com.craisinlord.talkbox.core.api.event;

public interface TalkboxListener {
    default void conversationStarted(ConversationStartedEvent event) {}

    default void nodeReached(NodeReachedEvent event) {}

    default void lineShown(LineShownEvent event) {}

    default void choiceMade(ChoiceMadeEvent event) {}

    default void conversationEnded(ConversationEndedEvent event) {}

    default void questChanged(QuestChangedEvent event) {}

    default void variableChanged(VariableChangedEvent event) {}

    default void itemsReceived(ItemsReceivedEvent event) {}

    default void triggerFired(TriggerFiredEvent event) {}

    default void affinityChanged(AffinityChangedEvent event) {}

    default void reputationChanged(ReputationChangedEvent event) {}

    default void giftGiven(GiftGivenEvent event) {}

    default void barkShown(BarkShownEvent event) {}

    default void sequenceStarted(SequenceStartedEvent event) {}

    default void sequenceEnded(SequenceEndedEvent event) {}

    default void npcAttack(NpcAttackEvent event) {}
}
