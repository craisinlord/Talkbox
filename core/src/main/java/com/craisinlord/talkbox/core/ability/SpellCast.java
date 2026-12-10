package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record SpellCast(System system, TbId spell, List<TbId> glyphs, int level) {
    public static final int MAX_LEVEL = 10;
    public static final int MAX_GLYPHS = 10;

    public enum System {
        IRONS("irons_spellbooks"), ARS("ars_nouveau");

        private final String integration;

        System(String integration) {
            this.integration = integration;
        }

        public String integration() {
            return integration;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SpellCast {
        Objects.requireNonNull(system, "system");
        glyphs = glyphs == null ? List.of() : List.copyOf(glyphs);
        level = Math.max(1, Math.min(MAX_LEVEL, level));
        if (system == System.IRONS) {
            Objects.requireNonNull(spell, "spell");
        } else if (glyphs.isEmpty()) {
            throw new IllegalArgumentException("An Ars Nouveau spell needs glyphs");
        }
    }

    public String describe() {
        return system == System.IRONS ? spell.toString() : glyphs.toString();
    }
}
