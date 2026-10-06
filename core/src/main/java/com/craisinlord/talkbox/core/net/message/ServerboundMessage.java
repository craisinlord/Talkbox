package com.craisinlord.talkbox.core.net.message;

import java.util.UUID;

public sealed interface ServerboundMessage extends Message
        permits Hello, ClientReady, Advance, Choose, SubmitInput, HandInOffer,
        CloseRequest, TrackQuest, TradeCatalogRequest, TradeClosed, TradePurchaseMessage, SequenceSkipRequestMessage,
        SequenceInputMessage, AbandonQuest, LineCue, PickNpc, EditorOpen, EditorSave, EditorCommand {
    MessageCategory category();

    void dispatch(UUID sender, ServerboundHandler handler);
}
