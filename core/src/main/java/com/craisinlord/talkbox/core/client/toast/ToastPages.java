package com.craisinlord.talkbox.core.client.toast;

public final class ToastPages {
    public static final long DISPLAY_MS = 5000L;
    public static final long PAGE_MS = 1800L;

    private ToastPages() {}

    public static long displayMs(int pages) {
        return Math.max(DISPLAY_MS, pages * PAGE_MS);
    }

    public static int pageAt(long elapsedMs, int pages, double displayTimeMultiplier) {
        if (pages <= 1) {
            return 0;
        }
        double pageMs = displayMs(pages) * Math.max(0.0, displayTimeMultiplier) / pages;
        if (!(pageMs > 0.0)) {
            return 0;
        }
        return (int) Math.max(0L, Math.min(pages - 1L, (long) (elapsedMs / pageMs)));
    }
}
