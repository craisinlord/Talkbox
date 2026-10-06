package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.net.message.Advance;
import com.craisinlord.talkbox.core.net.message.Choose;
import com.craisinlord.talkbox.core.net.message.ClientReady;
import com.craisinlord.talkbox.core.net.message.CloseReason;
import com.craisinlord.talkbox.core.net.message.CloseRequest;
import com.craisinlord.talkbox.core.net.message.EditorCommand;
import com.craisinlord.talkbox.core.net.message.EditorOpen;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.core.net.message.HandInOffer;
import com.craisinlord.talkbox.core.net.message.Hello;
import com.craisinlord.talkbox.core.net.message.LineCue;
import com.craisinlord.talkbox.core.net.message.PickNpc;
import com.craisinlord.talkbox.core.net.message.SequenceInputMessage;
import com.craisinlord.talkbox.core.net.message.SequenceSkipRequestMessage;
import com.craisinlord.talkbox.core.net.message.ServerboundHandler;
import com.craisinlord.talkbox.core.net.message.SubmitInput;
import com.craisinlord.talkbox.core.net.message.AbandonQuest;
import com.craisinlord.talkbox.core.net.message.TrackQuest;
import com.craisinlord.talkbox.core.net.message.TradeCatalogRequest;
import com.craisinlord.talkbox.core.net.message.TradeClosed;
import com.craisinlord.talkbox.core.net.message.TradePurchaseMessage;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.InputResult;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

final class ServerInbound implements ServerboundHandler {
    private final TalkboxServer server;
    private final ServerSessions sessions;

    ServerInbound(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    @Override
    public void onHello(UUID player, Hello message) {
        server.platform().log().debug("Talkbox client " + player + " runs " + message.modVersion());
    }

    @Override
    public void onClientReady(UUID player, ClientReady message) {
        server.clientReady(player);
    }

    @Override
    public void onAdvance(UUID player, Advance message) {
        input(player, message.sessionId(), session -> session.advance(message.seq()));
    }

    @Override
    public void onLineCue(UUID player, LineCue message) {
        sessions.active(player, message.sessionId()).ifPresent(session -> {
            if (sessions.link(session.id()).filter(sessions::inRange).isPresent()) {
                session.cuesReached(message.seq(), message.reached());
            }
        });
    }

    @Override
    public void onChoose(UUID player, Choose message) {
        input(player, message.sessionId(), session -> session.choose(message.seq(), message.choiceKey()));
    }

    @Override
    public void onSubmitInput(UUID player, SubmitInput message) {
        input(player, message.sessionId(), session -> session.submitInput(message.seq(), message.text()));
    }

    @Override
    public void onHandInOffer(UUID player, HandInOffer message) {
        input(player, message.sessionId(), session -> session.handIn(message.seq(), message.offeredCount()));
    }

    @Override
    public void onCloseRequest(UUID player, CloseRequest message) {
        sessions.active(player, message.sessionId()).ifPresent(ConversationSession::close);
    }

    @Override
    public void onTrackQuest(UUID player, TrackQuest message) {
        server.online(player).ifPresent(online -> {
            if (message.tracked()) {
                online.quests().track(message.questId());
            } else {
                online.quests().untrack(message.questId());
            }
        });
    }

    @Override
    public void onPickNpc(UUID player, PickNpc message) {
        server.wands().pick(player, message);
    }

    @Override
    public void onEditorOpen(UUID player, EditorOpen message) {
        server.editor().openRequested(player);
    }

    @Override
    public void onEditorSave(UUID player, EditorSave message) {
        server.editor().save(player, message);
    }

    @Override
    public void onEditorCommand(UUID player, EditorCommand message) {
        server.editor().command(player, message);
    }

    @Override
    public void onTradeCatalogRequest(UUID player, TradeCatalogRequest message) {
        server.trades().catalogRequested(player);
    }

    @Override
    public void onAbandonQuest(UUID player, AbandonQuest message) {
        server.online(player).ifPresent(online -> online.quests().abandon(message.questId()));
    }

    @Override
    public void onTradeClosed(UUID player, TradeClosed message) {
        server.trades().closedByClient(player, message.sessionId());
        input(player, message.sessionId(), session -> session.finishTrade(message.seq()));
    }

    @Override
    public void onTradePurchase(UUID player, TradePurchaseMessage message) {
        Optional<SessionLink> link = sessions.active(player, message.sessionId()).flatMap(session -> sessions.link(session.id()));
        if (link.isPresent() && !sessions.inRange(link.get())) {
            sessions.end(player, CloseReason.OUT_OF_RANGE, "Player is out of range");
            return;
        }
        server.trades().purchase(player, message.payload(), sessions.effects());
    }

    @Override
    public void onSequenceSkipRequest(UUID player, SequenceSkipRequestMessage message) {
        server.sequences().service().onSkipRequest(player, message.payload());
    }

    @Override
    public void onSequenceInput(UUID player, SequenceInputMessage message) {
        server.sequences().service().onInput(player, message.payload());
    }

    private void input(UUID player, UUID sessionId, Function<ConversationSession, InputResult> action) {
        Optional<ConversationSession> found = sessions.active(player, sessionId);
        if (found.isEmpty()) {
            return;
        }
        ConversationSession session = found.get();
        Optional<SessionLink> link = sessions.link(session.id());
        if (link.isPresent() && !sessions.inRange(link.get())) {
            sessions.end(player, CloseReason.OUT_OF_RANGE, "Player is out of range");
            return;
        }
        InputResult result = action.apply(session);
        if (result.accepted() || result.rejection() == InputResult.Rejection.SESSION_ENDED || !session.isActive()) {
            return;
        }
        server.platform().log().debug("Talkbox rejected input from " + player + ": " + result.rejection() + " " + result.detail());
        if (result.recoverable() && session.reopenPrompt()) {
            return;
        }
        if (session.isActive()) {
            sessions.end(player, CloseReason.ERROR, "Rejected input: " + result.detail());
        }
    }
}
