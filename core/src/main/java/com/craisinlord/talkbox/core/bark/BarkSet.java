package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.parse.Keys;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record BarkSet(TbId id, int format, TbId speaker, int globalCooldownTicks, List<Bark> barks) {
    public static final int CURRENT_FORMAT = 1;
    public static final String REF_SEPARATOR = "#";

    public BarkSet {
        Objects.requireNonNull(id, "id");
        barks = barks == null ? List.of() : List.copyOf(barks);
        globalCooldownTicks = Math.max(0, globalCooldownTicks);
    }

    public String ref(Bark bark) {
        return ref(bark.key());
    }

    public String ref(String barkKey) {
        return id + REF_SEPARATOR + barkKey;
    }

    public Optional<Bark> bark(String key) {
        for (Bark bark : barks) {
            if (bark.key().equals(key)) {
                return Optional.of(bark);
            }
        }
        return Keys.position(key, barks.size()).stream().mapToObj(barks::get).findFirst();
    }

    public TbId speakerFor(Bark bark) {
        return bark.speaker() != null ? bark.speaker() : speaker;
    }
}
