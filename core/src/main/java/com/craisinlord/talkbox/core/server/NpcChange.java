package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

record NpcChange(Kind kind, String handle, NpcHandle now, boolean returns) {
    enum Kind { BOUND, UNBOUND, DIED, REMOVED }

    NpcChange {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(handle, "handle");
    }

    static NpcChange bound(NpcHandle now) {
        return new NpcChange(Kind.BOUND, now.handle(), now, false);
    }

    static NpcChange unbound(String handle) {
        return new NpcChange(Kind.UNBOUND, handle, null, false);
    }

    static NpcChange died(String handle, boolean returns) {
        return new NpcChange(Kind.DIED, handle, null, returns);
    }

    static NpcChange removed(String handle) {
        return new NpcChange(Kind.REMOVED, handle, null, false);
    }

    boolean rebinds() {
        return kind == Kind.BOUND || kind == Kind.UNBOUND;
    }
}
