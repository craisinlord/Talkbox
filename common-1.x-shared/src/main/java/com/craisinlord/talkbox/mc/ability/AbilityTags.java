package com.craisinlord.talkbox.mc.ability;

import java.util.UUID;

public final class AbilityTags {
    public static final String MOUNT = "talkbox.mount";
    public static final String PET = "talkbox.pet";
    public static final String TEMPORARY = "talkbox.temporary";
    public static final String OWNER_PREFIX = "talkbox.owner.";

    private AbilityTags() {}

    public static String owner(UUID npc) {
        return OWNER_PREFIX + npc;
    }
}
