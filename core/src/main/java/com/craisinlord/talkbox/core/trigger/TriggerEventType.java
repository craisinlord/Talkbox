package com.craisinlord.talkbox.core.trigger;

import java.util.Locale;
import java.util.Optional;

public enum TriggerEventType {
    REGION("region"),
    ITEM_USE("item_use"),
    FIRST_JOIN("first_join"),
    JOIN("join"),
    ADVANCEMENT("advancement"),
    QUEST("quest"),
    DEATH("death"),
    RESPAWN("respawn"),
    DIMENSION_CHANGE("dimension_change"),
    SLEEP("sleep"),
    KILL("kill"),
    FLAG("flag"),
    AFFINITY_TIER("affinity_tier"),
    NPC_DIED("npc_died"),
    NPC_RESPAWNED("npc_respawned"),
    CUSTOM("custom"),
    ADDON("addon");

    private final String id;

    TriggerEventType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public TriggerEventType family() {
        return this == FIRST_JOIN ? JOIN : this;
    }

    public static Optional<TriggerEventType> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("talkbox:")) {
            normalized = normalized.substring("talkbox:".length());
        }
        for (TriggerEventType type : values()) {
            if (type != ADDON && type.id.equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    public static String names() {
        StringBuilder text = new StringBuilder();
        for (TriggerEventType type : values()) {
            if (type == ADDON) {
                continue;
            }
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(type.id);
        }
        return text.toString();
    }
}
