package com.craisinlord.talkbox.core.combat;

public record BossView(boolean found, boolean alive, String phase, float health, String entity) {
    public static final BossView MISSING = new BossView(false, false, null, 0, null);

    public BossView(boolean found, boolean alive, String phase, float health) {
        this(found, alive, phase, health, null);
    }
}
