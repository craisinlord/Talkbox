package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.net.message.ItemsReceived;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class ItemNotices implements ServerService {
    static final String FEATURE = "itemToasts";

    private final TalkboxServer server;
    private final Map<UUID, List<ReceivedItem>> pending = new LinkedHashMap<>();

    ItemNotices(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "item notices";
    }

    void received(UUID player, List<ReceivedItem> items, boolean toast) {
        if (items.isEmpty()) {
            return;
        }
        List<ReceivedItem> received = List.copyOf(items);
        server.react("items listener", () -> TalkboxEvents.GLOBAL.itemsReceived(player, received));
        if (!toast || !server.config().features().isEnabled(FEATURE)) {
            return;
        }
        List<ReceivedItem> list = pending.computeIfAbsent(player, key -> new ArrayList<>());
        for (ReceivedItem item : items) {
            add(list, item);
        }
    }

    void flush() {
        if (pending.isEmpty()) {
            return;
        }
        Map<UUID, List<ReceivedItem>> due = new LinkedHashMap<>(pending);
        pending.clear();
        due.forEach((player, items) -> {
            if (server.isReady(player)) {
                server.outbound().send(player, message(items));
            }
        });
    }

    @Override
    public void playerLeft(UUID player) {
        pending.remove(player);
    }

    @Override
    public void stop() {
        pending.clear();
    }

    static ItemsReceived message(List<ReceivedItem> items) {
        List<ReceivedItem> shown = new ArrayList<>();
        for (ReceivedItem item : items.subList(0, Math.min(items.size(), ItemsReceived.MAX_ITEMS))) {
            String name = item.nameKeyOrText() == null ? null : Texts.clip(item.nameKeyOrText(), ItemsReceived.MAX_NAME_CHARS);
            shown.add(new ReceivedItem(item.item(), Math.min(ItemsReceived.MAX_COUNT, item.count()), name));
        }
        return new ItemsReceived(shown, Math.min(ItemsReceived.MAX_COUNT, items.size() - shown.size()));
    }

    private static boolean same(ReceivedItem a, ReceivedItem b) {
        return a.item().equals(b.item()) && Objects.equals(a.nameKeyOrText(), b.nameKeyOrText());
    }

    private static void add(List<ReceivedItem> list, ReceivedItem item) {
        for (int i = 0; i < list.size(); i++) {
            if (same(list.get(i), item)) {
                list.set(i, new ReceivedItem(item.item(), (int) Math.min(Integer.MAX_VALUE, (long) list.get(i).count() + item.count()), item.nameKeyOrText()));
                return;
            }
        }
        list.add(item);
    }
}
