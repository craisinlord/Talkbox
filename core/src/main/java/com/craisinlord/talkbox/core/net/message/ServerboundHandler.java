package com.craisinlord.talkbox.core.net.message;

import java.util.UUID;

public interface ServerboundHandler {
    void onHello(UUID player, Hello message);

    void onClientReady(UUID player, ClientReady message);

    void onAdvance(UUID player, Advance message);

    default void onLineCue(UUID player, LineCue message) {}

    void onChoose(UUID player, Choose message);

    void onSubmitInput(UUID player, SubmitInput message);

    void onHandInOffer(UUID player, HandInOffer message);

    void onCloseRequest(UUID player, CloseRequest message);

    void onTrackQuest(UUID player, TrackQuest message);

    default void onAbandonQuest(UUID player, AbandonQuest message) {}

    default void onPickNpc(UUID player, PickNpc message) {}

    default void onEditorOpen(UUID player, EditorOpen message) {}

    default void onEditorSave(UUID player, EditorSave message) {}

    default void onEditorCommand(UUID player, EditorCommand message) {}

    default void onTradeCatalogRequest(UUID player, TradeCatalogRequest message) {}

    void onTradeClosed(UUID player, TradeClosed message);

    void onTradePurchase(UUID player, TradePurchaseMessage message);

    void onSequenceSkipRequest(UUID player, SequenceSkipRequestMessage message);

    void onSequenceInput(UUID player, SequenceInputMessage message);
}
