package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.Objects;

public record Tier(String id, TextSource name, double from) {
    public Tier {
        Objects.requireNonNull(id, "id");
        name = name == null ? TextSource.literal(id) : name;
        if (!Double.isFinite(from)) {
            throw new IllegalArgumentException("from must be finite");
        }
    }

    public String plainName() {
        return name.localized().text();
    }

    public Localized localizedName() {
        return name.localized();
    }
}
