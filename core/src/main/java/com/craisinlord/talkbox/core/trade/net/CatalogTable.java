package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record CatalogTable(TbId tradeId, String title, String titleKey, TbId npc, String npcName, String npcNameKey,
        List<CatalogOffer> offers) {
    public CatalogTable {
        Objects.requireNonNull(tradeId, "tradeId");
        title = title == null ? "" : title;
        offers = List.copyOf(offers);
        TradeNetLimits.range(offers.size(), 0, TradeNetLimits.MAX_OFFERS, "offers");
        Set<String> keys = new HashSet<>();
        for (CatalogOffer offer : offers) {
            if (!keys.add(offer.key())) {
                throw new IllegalArgumentException("Duplicate offer key '" + offer.key() + "'");
            }
        }
        if (npc == null && (npcName != null || npcNameKey != null)) {
            throw new IllegalArgumentException("An NPC name needs an NPC id");
        }
    }

    public boolean hasNpc() {
        return npc != null;
    }

    public CatalogTable withOffers(List<CatalogOffer> replaced) {
        return new CatalogTable(tradeId, title, titleKey, npc, npcName, npcNameKey, replaced);
    }

    public static CatalogTable read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new CatalogTable(
                r.readId(),
                r.readString(TradeNetLimits.MAX_TITLE_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readNullableId(),
                r.readNullableString(TradeNetLimits.MAX_NPC_NAME_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readList(TradeNetLimits.MAX_OFFERS, CatalogOffer::read)), in);
    }

    public void write(ByteWriter out) {
        out.writeId(tradeId);
        out.writeString(title, TradeNetLimits.MAX_TITLE_CHARS);
        out.writeNullableString(titleKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableId(npc);
        out.writeNullableString(npcName, TradeNetLimits.MAX_NPC_NAME_CHARS);
        out.writeNullableString(npcNameKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeList(offers, TradeNetLimits.MAX_OFFERS, (o, offer) -> offer.write(o));
    }

    public int encodedSize() {
        ByteWriter out = new ByteWriter(256);
        write(out);
        return out.size();
    }
}
