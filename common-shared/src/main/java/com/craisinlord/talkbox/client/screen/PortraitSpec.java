package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.api.TbId;

public record PortraitSpec(Kind kind, TbId texture, int entityId) {
    public static final int NO_ENTITY = -1;
    public static final int LOCAL_PLAYER = -2;
    public static final PortraitSpec NONE = new PortraitSpec(Kind.NONE, null, NO_ENTITY);

    public enum Kind { NONE, TEXTURE, ENTITY, FACE }

    public static PortraitSpec texture(TbId texture) {
        return texture == null ? NONE : new PortraitSpec(Kind.TEXTURE, texture, NO_ENTITY);
    }

    public static PortraitSpec entity(int entityId) {
        return new PortraitSpec(Kind.ENTITY, null, entityId);
    }

    public static PortraitSpec face(int entityId) {
        return new PortraitSpec(Kind.FACE, null, entityId);
    }

    public boolean visible() {
        return kind != Kind.NONE;
    }
}
