package com.craisinlord.talkbox.core.wand;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record WandTarget(Kind kind, String handle) {
    public enum Kind { ENTITY, BLOCK, WAND }

    public static final int MAX_HANDLE_CHARS = 512;
    public static final WandTarget WAND = new WandTarget(Kind.WAND, "");

    public WandTarget {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(handle, "handle");
        if (handle.length() > MAX_HANDLE_CHARS || handle.isEmpty() != (kind == Kind.WAND)) {
            throw new IllegalArgumentException("bad handle for " + kind + ": " + handle.length() + " chars");
        }
    }

    public static WandTarget entity(String uuid) {
        return new WandTarget(Kind.ENTITY, uuid);
    }

    public static WandTarget block(String handle) {
        return new WandTarget(Kind.BLOCK, handle);
    }

    public boolean isWand() {
        return kind == Kind.WAND;
    }

    public static WandTarget read(ByteReader in) throws MalformedMessageException {
        Kind kind = in.readEnum(Kind.class);
        String handle = in.readString(MAX_HANDLE_CHARS);
        try {
            return new WandTarget(kind, handle);
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    public void write(ByteWriter out) {
        out.writeEnum(kind);
        out.writeString(handle, MAX_HANDLE_CHARS);
    }
}
