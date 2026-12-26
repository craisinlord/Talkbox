package com.craisinlord.talkbox.core.trade.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.TradeClosed;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.OfferPayload;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import com.craisinlord.talkbox.core.trade.net.TradeClose;
import com.craisinlord.talkbox.core.trade.net.TradeNetLimits;
import com.craisinlord.talkbox.core.trade.net.TradeOpen;
import com.craisinlord.talkbox.core.trade.net.TradePurchase;
import com.craisinlord.talkbox.core.trade.net.TradePurchaseResult;
import com.craisinlord.talkbox.core.trade.net.TradeUpdate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ClientTradeModel {
    private static final int NONE = -1;

    private UUID sessionId;
    private int seq;
    private TbId tradeId;
    private String title = "";
    private String titleKey;
    private List<OfferPayload> offers = List.of();
    private int selected = NONE;
    private int quantity = 1;
    private int nextRequestId;
    private int pendingRequest = NONE;
    private ResultMessage lastResult;
    private long version;

    public void open(TradeOpen message) {
        if (!message.sessionId().equals(sessionId)) {
            nextRequestId = 0;
        }
        sessionId = message.sessionId();
        seq = message.seq();
        tradeId = message.tradeId();
        title = message.title();
        titleKey = message.titleKey();
        offers = message.offers();
        pendingRequest = NONE;
        lastResult = null;
        quantity = 1;
        selected = firstPurchasable();
        version++;
    }

    public boolean update(TradeUpdate message) {
        if (!isOpen() || !sessionId.equals(message.sessionId())) {
            return false;
        }
        String selectedKey = selectedOffer().map(OfferPayload::key).orElse(null);
        offers = message.offers();
        selected = selectedKey == null ? NONE : indexOf(selectedKey);
        if (selected == NONE && !offers.isEmpty()) {
            selected = firstPurchasable();
            quantity = 1;
        }
        clampQuantity();
        version++;
        return true;
    }

    public boolean onResult(TradePurchaseResult message) {
        if (!isOpen() || !sessionId.equals(message.sessionId())) {
            return false;
        }
        if (message.requestId() == pendingRequest) {
            pendingRequest = NONE;
        }
        lastResult = new ResultMessage(message.offerKey(), message.success(), message.reason(), message.message());
        version++;
        return true;
    }

    public boolean onClose(TradeClose message) {
        if (!isOpen() || !sessionId.equals(message.sessionId())) {
            return false;
        }
        reset();
        return true;
    }

    public void reset() {
        sessionId = null;
        seq = 0;
        tradeId = null;
        title = "";
        titleKey = null;
        offers = List.of();
        selected = NONE;
        quantity = 1;
        nextRequestId = 0;
        pendingRequest = NONE;
        lastResult = null;
        version++;
    }

    public boolean select(int index) {
        if (index < 0 || index >= offers.size() || index == selected) {
            return false;
        }
        selected = index;
        quantity = 1;
        version++;
        return true;
    }

    public boolean selectKey(String key) {
        int index = indexOf(key);
        return index != NONE && select(index);
    }

    public boolean moveSelection(int delta) {
        if (offers.isEmpty() || delta == 0) {
            return false;
        }
        int start = selected == NONE ? (delta > 0 ? -1 : 0) : selected;
        int next = Math.floorMod(start + delta, offers.size());
        return select(next);
    }

    public boolean setQuantity(int value) {
        int clamped = Math.max(1, Math.min(maxQuantity(), value));
        if (clamped == quantity) {
            return false;
        }
        quantity = clamped;
        version++;
        return true;
    }

    public boolean adjustQuantity(int delta) {
        return setQuantity(quantity + delta);
    }

    public boolean setMaxQuantity() {
        return setQuantity(maxQuantity());
    }

    public boolean canPurchase() {
        if (!isOpen() || pendingRequest != NONE) {
            return false;
        }
        Optional<OfferPayload> offer = selectedOffer();
        return offer.isPresent() && offer.get().purchasable() && quantity <= offer.get().maxTimes();
    }

    public Optional<TradePurchase> purchase() {
        if (!canPurchase()) {
            return Optional.empty();
        }
        int requestId = nextRequestId++;
        pendingRequest = requestId;
        lastResult = null;
        version++;
        return Optional.of(new TradePurchase(sessionId, seq, requestId, selectedOffer().get().key(), quantity));
    }

    public Optional<TradeClosed> close() {
        if (!isOpen()) {
            return Optional.empty();
        }
        TradeClosed message = new TradeClosed(sessionId, seq);
        reset();
        return Optional.of(message);
    }

    public boolean isOpen() {
        return sessionId != null;
    }

    public Optional<UUID> sessionId() {
        return Optional.ofNullable(sessionId);
    }

    public int seq() {
        return seq;
    }

    public Optional<TbId> tradeId() {
        return Optional.ofNullable(tradeId);
    }

    public String title() {
        return title;
    }

    public String titleKey() {
        return titleKey;
    }

    public List<OfferPayload> offers() {
        return offers;
    }

    public int selectedIndex() {
        return selected;
    }

    public Optional<OfferPayload> selectedOffer() {
        return selected >= 0 && selected < offers.size() ? Optional.of(offers.get(selected)) : Optional.empty();
    }

    public int quantity() {
        return quantity;
    }

    public int maxQuantity() {
        return selectedOffer().map(offer -> Math.max(1, Math.min(TradeNetLimits.MAX_TIMES, offer.maxTimes()))).orElse(1);
    }

    public boolean pending() {
        return pendingRequest != NONE;
    }

    public Optional<ResultMessage> lastResult() {
        return Optional.ofNullable(lastResult);
    }

    public long version() {
        return version;
    }

    public List<TradeRow> rows() {
        List<TradeRow> rows = new ArrayList<>(offers.size());
        for (int i = 0; i < offers.size(); i++) {
            OfferPayload offer = offers.get(i);
            rows.add(new TradeRow(i, offer.key(), offer.kind(), i == selected, offer.locked(), offer.affordable(), offer.soldOut(),
                    offer.stock(), offer.costs(), offer.results(), offer.description(), offer.descriptionKey(), offer.hint(),
                    offer.hintKey()));
        }
        return rows;
    }

    public Optional<TradeDetails> details() {
        Optional<OfferPayload> found = selectedOffer();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        OfferPayload offer = found.get();
        List<CostLine> costs = new ArrayList<>();
        for (CostLine cost : offer.costs()) {
            long total = cost.amount() * quantity;
            costs.add(new CostLine(cost.kind(), cost.id(), cost.tag(), total, cost.components(), cost.label(), cost.labelKey(),
                    cost.enough() && quantity <= offer.maxTimes()));
        }
        List<ResultLine> results = new ArrayList<>();
        for (ResultLine result : offer.results()) {
            results.add(new ResultLine(result.kind(), result.id(), result.amount() * quantity, result.components(), result.label(),
                    result.labelKey()));
        }
        return Optional.of(new TradeDetails(offer, quantity, maxQuantity(), costs, results, canPurchase()));
    }

    private int firstPurchasable() {
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).purchasable()) {
                return i;
            }
        }
        return offers.isEmpty() ? NONE : 0;
    }

    private int indexOf(String key) {
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).key().equals(key)) {
                return i;
            }
        }
        return NONE;
    }

    private void clampQuantity() {
        quantity = Math.max(1, Math.min(maxQuantity(), quantity));
    }
}
