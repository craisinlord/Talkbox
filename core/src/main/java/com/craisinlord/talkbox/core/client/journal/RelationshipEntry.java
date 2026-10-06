package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import java.util.List;
import java.util.Objects;

public record RelationshipEntry(
        RelationshipSync.Kind kind,
        TbId id,
        String name,
        String title,
        String tierId,
        String tierName,
        int tierIndex,
        int tierCount,
        double value,
        double min,
        double max,
        double tierFrom,
        Double nextFrom,
        boolean giftedToday,
        List<Double> ticks) {
    public RelationshipEntry {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        name = name == null || name.isEmpty() ? id.toString() : name;
        title = title == null ? "" : title;
        tierId = tierId == null ? "" : tierId;
        tierName = tierName == null ? "" : tierName;
        ticks = ticks == null ? List.of() : List.copyOf(ticks);
    }

    public static RelationshipEntry from(RelationshipSync.Entry entry) {
        return new RelationshipEntry(entry.kind(), entry.id(), entry.name(), entry.title(), entry.tierId(), entry.tierName(), entry.tierIndex(),
                entry.tierCount(), entry.value(), entry.min(), entry.max(), entry.tierFrom(), entry.nextFrom(), entry.giftedToday(), entry.ticks());
    }

    public boolean isNpc() {
        return kind == RelationshipSync.Kind.NPC;
    }

    public double fraction() {
        return position(value);
    }

    public double position(double at) {
        double span = max - min;
        return span <= 0 ? 0 : Math.max(0, Math.min(1, (at - min) / span));
    }

    public double progress() {
        double top = nextFrom == null ? max : nextFrom;
        double span = top - tierFrom;
        if (span <= 0) {
            return 1.0;
        }
        return Math.max(0, Math.min(1, (value - tierFrom) / span));
    }

    public long rounded() {
        return Math.round(value);
    }
}
