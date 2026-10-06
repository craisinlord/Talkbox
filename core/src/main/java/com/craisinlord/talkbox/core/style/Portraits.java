package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Map;

public record Portraits(boolean live, boolean face, Map<String, TbId> textures) {
    public static final String NEUTRAL = "neutral";
    public static final String DEFAULT = "default";
    public static final Portraits NONE = new Portraits(false, Map.of());

    public Portraits(boolean live, Map<String, TbId> textures) {
        this(live, false, textures);
    }

    public Portraits {
        textures = textures == null ? Map.of() : Map.copyOf(textures);
    }

    public TbId textureFor(String mood) {
        if (mood != null) {
            TbId exact = textures.get(mood);
            if (exact != null) {
                return exact;
            }
        }
        TbId neutral = textures.get(NEUTRAL);
        return neutral != null ? neutral : textures.get(DEFAULT);
    }

    public boolean isEmpty() {
        return !live && !face && textures.isEmpty();
    }
}
