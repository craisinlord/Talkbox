package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class BlipSounds {
    private static final int MAX_KNOWN = 64;

    private final Map<String, Optional<TbId>> known = new HashMap<>();

    public TbId of(Blip blip) {
        Optional<TbId> found = known.get(blip.sound());
        if (found == null) {
            if (known.size() >= MAX_KNOWN) {
                known.clear();
            }
            found = Optional.ofNullable(TbId.tryParse(blip.sound(), TbId.DEFAULT_NAMESPACE));
            known.put(blip.sound(), found);
        }
        return found.orElse(null);
    }
}
