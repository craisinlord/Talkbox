package com.craisinlord.talkbox.core.client.journal;

import java.util.function.ToIntFunction;

public record RelationshipRow(String tier, int tierX, int giftX, int giftRight, String name, String title, int titleX, int textX, int textRight,
        boolean cut) {
    public static final String GIFT_MARK = "♥";
    public static final String SEPARATOR = "  ";
    public static final String ELLIPSIS = "…";
    public static final int NONE = -1;
    private static final int MOUSE_OFFSET = 12;

    public enum Hover { NONE, GIFT, TEXT }

    public static RelationshipRow of(RelationshipEntry entry, int x, int width, ToIntFunction<String> measure) {
        String tier = entry.tierName().isEmpty() ? Long.toString(entry.rounded()) : entry.tierName() + SEPARATOR + entry.rounded();
        int gap = measure.applyAsInt(SEPARATOR);
        int tierX = x + width - measure.applyAsInt(tier);
        int giftX = NONE;
        int giftRight = NONE;
        int right = tierX - gap;
        if (entry.giftedToday()) {
            giftRight = right;
            giftX = giftRight - measure.applyAsInt(GIFT_MARK);
            right = giftX - gap;
        }
        int room = Math.max(0, right - x);
        String name = ellipsize(entry.name(), room, measure);
        int titleX = x + measure.applyAsInt(name) + gap;
        String title = ellipsize(entry.title(), right - titleX, measure);
        boolean cut = !name.equals(entry.name()) || !title.equals(entry.title());
        return new RelationshipRow(tier, tierX, giftX, giftRight, name, title, titleX, x, right, cut);
    }

    public Hover hover(double mouseX, double mouseY, int y, int lineHeight, int top, int bottom) {
        if (mouseY < Math.max(y, top) || mouseY >= Math.min(y + lineHeight, bottom)) {
            return Hover.NONE;
        }
        if (giftX != NONE && mouseX >= giftX && mouseX < giftRight) {
            return Hover.GIFT;
        }
        return cut && mouseX >= textX && mouseX < textRight ? Hover.TEXT : Hover.NONE;
    }

    public int tooltipX(Hover hover) {
        return (hover == Hover.GIFT ? giftX : textX) - MOUSE_OFFSET;
    }

    public static int tooltipY(int belowRow) {
        return belowRow + MOUSE_OFFSET;
    }

    public static String ellipsize(String text, int width, ToIntFunction<String> measure) {
        if (text.isEmpty() || measure.applyAsInt(text) <= width) {
            return text;
        }
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String shown = text.substring(0, end).stripTrailing() + ELLIPSIS;
            if (end > 0 && measure.applyAsInt(shown) <= width) {
                return shown;
            }
        }
        return "";
    }
}
