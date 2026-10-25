package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import java.util.Locale;
import java.util.Objects;

public record GiftOutcome(Result result, GiftCategory category, TbId item, int taken, double amount) {
    public enum Result { GIVEN, REFUSED, EMPTY, LIMIT, UNAVAILABLE }

    public static final GiftOutcome UNAVAILABLE = new GiftOutcome(Result.UNAVAILABLE, null, null, 0, 0);
    public static final GiftOutcome EMPTY_HAND = new GiftOutcome(Result.EMPTY, null, null, 0, 0);

    public GiftOutcome {
        Objects.requireNonNull(result, "result");
        taken = Math.max(0, taken);
    }

    public static GiftOutcome given(GiftCategory category, TbId item, int taken, double amount) {
        return new GiftOutcome(Result.GIVEN, category, item, taken, amount);
    }

    public static GiftOutcome refused(TbId item) {
        return new GiftOutcome(Result.REFUSED, GiftCategory.REFUSED, item, 0, 0);
    }

    public static GiftOutcome limit(GiftCategory category, TbId item) {
        return new GiftOutcome(Result.LIMIT, category, item, 0, 0);
    }

    public static GiftOutcome empty(TbId item) {
        return new GiftOutcome(Result.EMPTY, null, item, 0, 0);
    }

    public boolean given() {
        return result == Result.GIVEN;
    }

    public String describe() {
        String name = result.name().toLowerCase(Locale.ROOT);
        if (result == Result.GIVEN && category != null) {
            return name + " " + category.id() + (item == null ? "" : " " + item) + " (" + amount + ")";
        }
        return item == null ? name : name + " " + item;
    }
}
