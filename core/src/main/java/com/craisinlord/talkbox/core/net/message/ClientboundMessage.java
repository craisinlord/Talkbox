package com.craisinlord.talkbox.core.net.message;

public sealed interface ClientboundMessage extends Message
        permits Hello, ProtocolMismatch, SyncSettings, OpenConversation, ShowLine, ShowChoices,
        RequestHandIn, RequestInput, CloseConversation, QuestDelta, QuestRemoved,
        MarkerUpdate, DebugTrace, TradeOpenMessage, TradeUpdateMessage, TradePurchaseResultMessage,
        TradeCloseMessage, TradeCatalogMessage, SequenceStartMessage, SequenceCuesMessage, SequenceEndMessage, SequenceMusicMessage,
        BarkShowMessage, BarkClearMessage, NpcEmoteMessage, RelationshipSyncMessage, ItemsReceived, ShowToast, QuestWaypointsMessage,
        NpcLookMessage, NpcFacingMessage, ConversationPause, ConversationCast, NpcGestureMessage, OpenNpcPicker, EditorOpened, EditorResult {
    void dispatch(ClientboundHandler handler);
}
