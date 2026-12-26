package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentDiff;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.message.TradeCatalogMessage;
import com.craisinlord.talkbox.core.net.message.TradeCloseMessage;
import com.craisinlord.talkbox.core.net.message.TradeOpenMessage;
import com.craisinlord.talkbox.core.net.message.TradePurchaseResultMessage;
import com.craisinlord.talkbox.core.net.message.TradeUpdateMessage;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.InputResult;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.trade.TradeCategoryLoader;
import com.craisinlord.talkbox.core.trade.TradeTable;
import com.craisinlord.talkbox.core.trade.net.TradeCatalog;
import com.craisinlord.talkbox.core.trade.net.TradeCatalogs;
import com.craisinlord.talkbox.core.trade.net.TradeClose;
import com.craisinlord.talkbox.core.trade.net.TradePayloads;
import com.craisinlord.talkbox.core.trade.net.TradePurchase;
import com.craisinlord.talkbox.core.trade.net.TradeTexts;
import com.craisinlord.talkbox.core.trade.net.TradeUpdate;
import com.craisinlord.talkbox.core.trade.server.PurchaseExchange;
import com.craisinlord.talkbox.core.trade.server.TradeSessions;
import com.craisinlord.talkbox.core.trade.service.PurchaseResult;
import com.craisinlord.talkbox.core.trade.service.PurchaseStatus;
import com.craisinlord.talkbox.core.trade.service.TradeService;
import com.craisinlord.talkbox.core.trade.stock.TradeStockCodec;
import com.craisinlord.talkbox.core.trade.stock.TradeStocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

final class TradeBridge implements ServerService {
    static final String FEATURE = "trades";
    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final TradeSessions trades = new TradeSessions(TradeService.standard());
    private final Set<UUID> readers = new HashSet<>();
    private List<byte[]> catalog;

    TradeBridge(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    @Override
    public String serviceName() {
        return "trades";
    }

    @Override
    public void contentReloaded(ContentSet content) {
        catalog = null;
        server.readyIds().stream().filter(readers::contains).forEach(this::sendCatalog);
    }

    private boolean enabled() {
        return server.config().features().isEnabled(FEATURE);
    }

    TradeSessions trades() {
        return trades;
    }

    void catalogRequested(UUID player) {
        if (!readers.contains(player)) {
            sendCatalog(player);
            readers.add(player);
        }
    }

    private void sendCatalog(UUID player) {
        if (catalog == null) {
            List<byte[]> frames = new ArrayList<>();
            for (TradeCatalog part : buildCatalog()) {
                try {
                    frames.addAll(server.outbound().encode(new TradeCatalogMessage(part)));
                } catch (RuntimeException e) {
                    server.platform().log().error("Talkbox could not encode a part of the trade catalog", e);
                }
            }
            catalog = frames;
        }
        server.outbound().sendEncoded(player, catalog);
    }

    private List<TradeCatalog> buildCatalog() {
        if (enabled()) {
            try {
                return TradeCatalogs.standard().messages(server.content().content());
            } catch (RuntimeException e) {
                server.platform().log().error("Talkbox could not build the trade catalog", e);
            }
        }
        return List.of(TradeCatalog.complete(List.of()));
    }

    InputResult open(ConversationSession session, SessionLink link, ConversationEffect.OpenTrade effect, SessionEffects effects) {
        UUID player = link.player();
        if (!enabled()) {
            server.platform().log().debug("Talkbox trades are turned off; " + effect.trade() + " did not open");
            return session.finishTrade(effect.seq());
        }
        Optional<TradeTable> table = TradeCategoryLoader.find(server.content().content(), effect.trade());
        Optional<OnlinePlayer> online = server.online(player);
        if (table.isEmpty() || online.isEmpty()) {
            server.platform().log().warn("Talkbox could not open trade " + effect.trade() + " in " + session.dialogue()
                    + (table.isEmpty() ? ": unknown trade table" : ": player state is not loaded"));
            return session.finishTrade(effect.seq());
        }
        server.outbound().send(player, new TradeOpenMessage(trades.open(player, session.id(), SessionEffects.seq(effect.seq()),
                table.get(), session.context(), stocks(online.get()), texts(session, link, effects))));
        return InputResult.ACCEPTED;
    }

    void purchase(UUID player, TradePurchase message, SessionEffects effects) {
        Optional<OnlinePlayer> online = server.online(player);
        if (online.isEmpty() || !enabled()) {
            replyUnavailable(player, message);
            return;
        }
        Optional<ConversationSession> session = sessions.active(player, message.sessionId());
        Optional<SessionLink> link = session.flatMap(found -> sessions.link(found.id()));
        ActionContext ctx = session.isPresent()
                ? session.get().context()
                : server.context(player, null, null, new HashMap<>(), new SplittableRandom(server.options().seeds().getAsLong()));
        TradeTexts texts = session.isPresent() && link.isPresent() ? texts(session.get(), link.get(), effects) : TradeTexts.PLAIN;
        String trade = trades.current(player).map(open -> open.tradeId().toString()).orElse("");
        PurchaseExchange[] done = new PurchaseExchange[1];
        try {
            server.reactions().turn(() -> done[0] = trades.purchase(player, message, ctx, stocks(online.get())));
        } catch (RuntimeException e) {
            if (done[0] == null) {
                replyUnavailable(player, message);
            } else {
                finish(player, trade, done[0]);
            }
            throw e;
        }
        finish(player, trade, done[0]);
        if (done[0].outcome() == PurchaseExchange.Outcome.PROCESSED) {
            Optional<TradeUpdate> update = server.online(player).flatMap(state -> trades.refresh(player, ctx, stocks(state), texts));
            update.ifPresent(next -> server.outbound().send(player, new TradeUpdateMessage(next)));
        }
    }

    private void finish(UUID player, String trade, PurchaseExchange exchange) {
        exchange.reply().ifPresent(reply -> server.outbound().send(player, new TradePurchaseResultMessage(reply)));
        PurchaseResult result = exchange.purchase();
        if (result != null && !result.issues().isEmpty()) {
            server.platform().log().warn("Talkbox trade " + trade + ", offer '" + result.offerKey() + "' x" + result.times() + " for "
                    + server.playerName(player) + " (" + result.status().serializedName() + "): " + String.join("; ", result.issues()));
        }
    }

    private void replyUnavailable(UUID player, TradePurchase message) {
        PurchaseResult result = PurchaseResult.failure(PurchaseStatus.UNAVAILABLE, message.offerKey(), message.times());
        server.outbound().send(player, new TradePurchaseResultMessage(TradePayloads.result(message.sessionId(), message.requestId(), result)));
    }

    void closedByClient(UUID player, UUID sessionId) {
        trades.closedByClient(player, sessionId);
    }

    void sessionEnded(UUID player, UUID sessionId) {
        trades.sessionEnded(player, sessionId).ifPresent(close -> server.outbound().send(player, new TradeCloseMessage(close)));
    }

    int openCount() {
        return trades.all().size();
    }

    RunningContent.Counts reload(ContentDiff diff) {
        int kept = 0;
        int refreshed = 0;
        for (TradeSessions.OpenTrade trade : trades.all()) {
            if (!diff.touches(ContentCategories.TRADE, trade.tradeId())) {
                kept++;
                continue;
            }
            Optional<TradeTable> table = TradeCategoryLoader.find(server.content().content(), trade.tradeId());
            if (table.isPresent() && refresh(trade, table.get())) {
                refreshed++;
            } else {
                close(trade);
            }
        }
        return new RunningContent.Counts(kept, refreshed, 0);
    }

    private boolean refresh(TradeSessions.OpenTrade trade, TradeTable table) {
        UUID player = trade.player();
        Optional<OnlinePlayer> online = server.online(player);
        Optional<ConversationSession> session = sessions.active(player, trade.sessionId());
        Optional<SessionLink> link = session.flatMap(found -> sessions.link(found.id()));
        if (online.isEmpty() || link.isEmpty() || !trades.replaceTable(trade, table)) {
            return false;
        }
        ActionContext ctx = session.get().context();
        TradeTexts texts = texts(session.get(), link.get(), sessions.effects());
        if (table.title().equals(trade.table().title())) {
            trades.refresh(player, ctx, stocks(online.get()), texts)
                    .ifPresent(update -> server.outbound().send(player, new TradeUpdateMessage(update)));
        } else {
            server.outbound().send(player, new TradeOpenMessage(trades.reopen(trade, table, ctx, stocks(online.get()), texts)));
        }
        return true;
    }

    private void close(TradeSessions.OpenTrade trade) {
        if (trades.closeByServer(trade.player()).isPresent()) {
            server.outbound().send(trade.player(), new TradeCloseMessage(new TradeClose(trade.sessionId())));
            sessions.active(trade.player(), trade.sessionId()).ifPresent(session -> session.finishTrade(trade.seq()));
        }
    }

    @Override
    public void playerLeft(UUID player) {
        readers.remove(player);
        trades.forget(player);
    }

    List<String> reset(UUID player, boolean global) {
        List<String> lines = new ArrayList<>();
        String name = server.playerName(player);
        server.storage().resetPlayerSection(player, TradeStockCodec.SECTION);
        lines.add("Reset trade stock of " + name);
        if (global) {
            server.storage().global().resetSection(TradeStockCodec.SECTION);
            lines.add("Reset global trade stock");
        }
        return lines;
    }

    private TradeStocks stocks(OnlinePlayer player) {
        return TradeStocks.of(player.state(), server.storage().global());
    }

    private static TradeTexts texts(ConversationSession session, SessionLink link, SessionEffects effects) {
        return TradeTexts.packed(effects.packer(session, link));
    }
}
