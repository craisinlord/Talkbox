package com.craisinlord.talkbox.compat.trade;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.core.trade.client.ClientTradeCatalog;
import com.craisinlord.talkbox.core.trade.net.CatalogOffer;
import com.craisinlord.talkbox.core.trade.net.CatalogTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record TradeEntry(CatalogTable table, CatalogOffer offer, int index) {
    public static List<TradeEntry> all() {
        ClientTradeCatalog catalog = catalog();
        return catalog == null ? List.of() : of(catalog.tables());
    }

    public static List<TradeEntry> of(List<CatalogTable> tables) {
        List<TradeEntry> entries = new ArrayList<>();
        for (CatalogTable table : tables) {
            for (int i = 0; i < table.offers().size(); i++) {
                entries.add(new TradeEntry(table, table.offers().get(i), i));
            }
        }
        return entries;
    }

    public static ClientTradeCatalog catalog() {
        TalkboxClientState state = TalkboxClient.state();
        if (state == null) {
            return null;
        }
        ClientTradeCatalog catalog = state.controller().tradeCatalog();
        catalog.want();
        return catalog;
    }

    public String path() {
        return "/trade/" + clean(table.tradeId().namespace()) + "/" + clean(table.tradeId().path()) + "/" + index + "_" + clean(offer.key());
    }

    private static String clean(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/';
            out.append(valid ? c : '_');
        }
        return out.toString();
    }
}
