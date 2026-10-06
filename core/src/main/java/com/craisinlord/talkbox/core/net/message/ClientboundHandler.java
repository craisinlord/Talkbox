package com.craisinlord.talkbox.core.net.message;

public interface ClientboundHandler {
    void onHello(Hello message);

    void onProtocolMismatch(ProtocolMismatch message);

    void onSyncSettings(SyncSettings message);

    void onOpenConversation(OpenConversation message);

    void onShowLine(ShowLine message);

    void onShowChoices(ShowChoices message);

    void onRequestHandIn(RequestHandIn message);

    void onRequestInput(RequestInput message);

    void onCloseConversation(CloseConversation message);

    void onQuestDelta(QuestDelta message);

    void onQuestRemoved(QuestRemoved message);

    void onMarkerUpdate(MarkerUpdate message);

    void onDebugTrace(DebugTrace message);

    void onTradeOpen(TradeOpenMessage message);

    void onTradeUpdate(TradeUpdateMessage message);

    void onTradePurchaseResult(TradePurchaseResultMessage message);

    void onTradeClose(TradeCloseMessage message);

    void onTradeCatalog(TradeCatalogMessage message);

    void onSequenceStart(SequenceStartMessage message);

    void onSequenceCues(SequenceCuesMessage message);

    void onSequenceEnd(SequenceEndMessage message);

    void onSequenceMusic(SequenceMusicMessage message);

    void onBarkShow(BarkShowMessage message);

    void onBarkClear(BarkClearMessage message);

    void onNpcEmote(NpcEmoteMessage message);

    void onNpcGesture(NpcGestureMessage message);

    default void onEditorOpened(EditorOpened message) {}

    default void onEditorResult(EditorResult message) {}

    default void onRelationshipSync(RelationshipSyncMessage message) {}

    default void onQuestWaypoints(QuestWaypointsMessage message) {}

    default void onItemsReceived(ItemsReceived message) {}

    default void onShowToast(ShowToast message) {}

    default void onOpenNpcPicker(OpenNpcPicker message) {}

    default void onNpcLook(NpcLookMessage message) {}

    default void onNpcFacing(NpcFacingMessage message) {}

    default void onConversationPause(ConversationPause message) {}

    default void onConversationCast(ConversationCast message) {}
}
