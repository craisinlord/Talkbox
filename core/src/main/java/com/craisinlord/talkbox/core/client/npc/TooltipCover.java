package com.craisinlord.talkbox.core.client.npc;

public final class TooltipCover {
    public static final long HOLD_MILLIS = 150L;

    private int entity = -1;
    private long shownAt;

    public void shown(int entityId, long nowMillis) {
        entity = entityId;
        shownAt = nowMillis;
    }

    public boolean covers(int entityId, long nowMillis) {
        return entity >= 0 && entity == entityId && nowMillis - shownAt <= HOLD_MILLIS;
    }

    public void clear() {
        entity = -1;
    }
}
