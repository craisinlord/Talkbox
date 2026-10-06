package com.craisinlord.talkbox.core.client.toast;

import com.craisinlord.talkbox.core.net.message.ItemsReceived;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

public final class ItemToasts {
    public static final String ONE_KEY = "talkbox.toast.item_received";
    public static final String SEVERAL_KEY = "talkbox.toast.items_received";
    public static final String MORE_KEY = "talkbox.toast.items_more";
    public static final String ONE_FALLBACK = "Item Received";
    public static final String SEVERAL_FALLBACK = "Items Received";
    public static final String MORE_FALLBACK = "and %s more";
    public static final int MAX_PAGES = 5;
    private static final String PLACEHOLDER = "%s";
    private static final String TIMES = " ×";

    private final ClientPlatform platform;
    private final BooleanSupplier enabled;

    public ItemToasts(ClientPlatform platform, BooleanSupplier enabled) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.enabled = Objects.requireNonNull(enabled, "enabled");
    }

    public void show(ItemsReceived message) {
        if (!enabled.getAsBoolean()) {
            return;
        }
        boolean several = message.items().size() + message.more() > 1;
        String title = several ? translate(SEVERAL_KEY, SEVERAL_FALLBACK) : translate(ONE_KEY, ONE_FALLBACK);
        platform.ui().showToast(title, pages(message));
    }

    List<ToastPage> pages(ItemsReceived message) {
        int total = message.items().size() + message.more();
        int named = total <= MAX_PAGES ? message.items().size() : Math.min(message.items().size(), MAX_PAGES - 1);
        List<ToastPage> pages = new ArrayList<>();
        for (ReceivedItem item : message.items().subList(0, named)) {
            pages.add(new ToastPage(label(item), item.item()));
        }
        if (total > named) {
            ReceivedItem next = message.items().get(Math.min(named, message.items().size() - 1));
            pages.add(new ToastPage(translate(MORE_KEY, MORE_FALLBACK).replace(PLACEHOLDER, Integer.toString(total - named)), next.item()));
        }
        return pages;
    }

    private String label(ReceivedItem item) {
        String name = item.nameKeyOrText() == null ? platform.itemName(item.item()) : translate(item.nameKeyOrText(), item.nameKeyOrText());
        return item.count() > 1 ? name + TIMES + item.count() : name;
    }

    private String translate(String key, String fallback) {
        String value = platform.translate(key, fallback);
        return value == null ? fallback : value;
    }
}
