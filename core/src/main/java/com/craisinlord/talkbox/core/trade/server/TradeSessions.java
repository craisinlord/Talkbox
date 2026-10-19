package com.craisinlord.talkbox.core.trade.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.trade.TradeTable;
import com.craisinlord.talkbox.core.trade.net.TradeClose;
import com.craisinlord.talkbox.core.trade.net.TradeOpen;
import com.craisinlord.talkbox.core.trade.net.TradePayloads;
import com.craisinlord.talkbox.core.trade.net.TradePurchase;
import com.craisinlord.talkbox.core.trade.net.TradeTexts;
import com.craisinlord.talkbox.core.trade.net.TradeUpdate;
import com.craisinlord.talkbox.core.trade.service.PurchaseResult;
import com.craisinlord.talkbox.core.trade.service.PurchaseStatus;
import com.craisinlord.talkbox.core.trade.service.TradeService;
import com.craisinlord.talkbox.core.trade.stock.TradeStocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TradeSessions {
    public record OpenTrade(UUID player, UUID sessionId, int seq, TradeTable table, int lastRequestId) {
        public OpenTrade {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(sessionId, "sessionId");
            Objects.requireNonNull(table, "table");
        }

        public TbId tradeId() {
            return table.id();
        }

        OpenTrade withRequest(int requestId) {
            return new OpenTrade(player, sessionId, seq, table, requestId);
        }
    }

    private final TradeService service;
    private final Map<UUID, OpenTrade> open = new ConcurrentHashMap<>();

    public TradeSessions(TradeService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    public TradeService service() {
        return service;
    }

    public TradeOpen open(UUID player, UUID sessionId, int seq, TradeTable table, EvalContext ctx, TradeStocks stocks, TradeTexts texts) {
        OpenTrade trade = new OpenTrade(player, sessionId, seq, table, -1);
        open.put(player, trade);
        return TradePayloads.open(sessionId, seq, service.view(table, ctx, stocks), texts);
    }

    public PurchaseExchange purchase(UUID player, TradePurchase message, ActionContext ctx, TradeStocks stocks, TradeTexts texts) {
        Objects.requireNonNull(message, "message");
        OpenTrade trade = open.get(player);
        if (trade == null || !trade.sessionId().equals(message.sessionId()) || trade.seq() != message.seq()) {
            PurchaseResult rejected = PurchaseResult.failure(PurchaseStatus.NOT_OPEN, message.offerKey(), message.times());
            return new PurchaseExchange(PurchaseExchange.Outcome.REJECTED, rejected,
                    Optional.of(TradePayloads.result(message.sessionId(), message.requestId(), rejected)), Optional.empty());
        }
        if (message.requestId() <= trade.lastRequestId()) {
            return new PurchaseExchange(PurchaseExchange.Outcome.DUPLICATE, null, Optional.empty(), Optional.empty());
        }
        open.put(player, trade.withRequest(message.requestId()));
        PurchaseResult result = service.purchase(trade.table(), message.offerKey(), message.times(), ctx, stocks);
        TradeUpdate update = TradePayloads.update(trade.sessionId(), service.view(trade.table(), ctx, stocks), texts);
        return new PurchaseExchange(PurchaseExchange.Outcome.PROCESSED, result,
                Optional.of(TradePayloads.result(trade.sessionId(), message.requestId(), result)), Optional.of(update));
    }

    public Optional<TradeUpdate> refresh(UUID player, EvalContext ctx, TradeStocks stocks, TradeTexts texts) {
        OpenTrade trade = open.get(player);
        if (trade == null) {
            return Optional.empty();
        }
        return Optional.of(TradePayloads.update(trade.sessionId(), service.view(trade.table(), ctx, stocks), texts));
    }

    public Optional<OpenTrade> current(UUID player) {
        return Optional.ofNullable(open.get(player));
    }

    public boolean isOpen(UUID player, UUID sessionId) {
        OpenTrade trade = open.get(player);
        return trade != null && trade.sessionId().equals(sessionId);
    }

    public Optional<OpenTrade> closedByClient(UUID player, UUID sessionId) {
        OpenTrade trade = open.get(player);
        if (trade == null || !trade.sessionId().equals(sessionId)) {
            return Optional.empty();
        }
        open.remove(player, trade);
        return Optional.of(trade);
    }

    public Optional<TradeClose> closeByServer(UUID player) {
        OpenTrade trade = open.remove(player);
        return trade == null ? Optional.empty() : Optional.of(new TradeClose(trade.sessionId()));
    }

    public Optional<TradeClose> sessionEnded(UUID player, UUID sessionId) {
        OpenTrade trade = open.get(player);
        if (trade == null || !trade.sessionId().equals(sessionId)) {
            return Optional.empty();
        }
        open.remove(player, trade);
        return Optional.of(new TradeClose(sessionId));
    }

    public List<OpenTrade> all() {
        return List.copyOf(open.values());
    }

    public boolean replaceTable(OpenTrade trade, TradeTable table) {
        return open.replace(trade.player(), trade, new OpenTrade(trade.player(), trade.sessionId(), trade.seq(), table, trade.lastRequestId()));
    }

    public TradeOpen reopen(OpenTrade trade, TradeTable table, EvalContext ctx, TradeStocks stocks, TradeTexts texts) {
        return TradePayloads.open(trade.sessionId(), trade.seq(), service.view(table, ctx, stocks), texts);
    }

    public List<OpenTrade> closeAll() {
        List<OpenTrade> closed = new ArrayList<>(open.values());
        open.clear();
        return closed;
    }

    public void forget(UUID player) {
        open.remove(player);
    }
}
