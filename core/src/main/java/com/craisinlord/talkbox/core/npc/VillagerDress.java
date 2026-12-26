package com.craisinlord.talkbox.core.npc;

import com.craisinlord.talkbox.core.api.TbId;

public record VillagerDress(TbId profession, TbId biome, TbId texture) {
    public static final int PARTS = 3;
    private static final String SEPARATOR = "|";

    public boolean wearsClothes() {
        return texture == null || profession != null || biome != null;
    }

    public String encode() {
        return text(profession) + SEPARATOR + text(biome) + SEPARATOR + text(texture);
    }

    public static VillagerDress decode(String text) {
        String[] parts = text == null ? new String[0] : text.split("\\" + SEPARATOR, -1);
        return parts.length != PARTS ? null : new VillagerDress(id(parts[0]), id(parts[1]), id(parts[2]));
    }

    private static String text(TbId id) {
        return id == null ? "" : id.toString();
    }

    private static TbId id(String text) {
        return text.isEmpty() ? null : TbId.tryParse(text, "minecraft");
    }
}
