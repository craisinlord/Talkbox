package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.DirectiveHook;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;
import java.util.UUID;

public record DirectiveSignal(NpcHandle npc, Kind kind, UUID player, TbId awaitEvent, DirectiveHook hook) {
    public static final TbId NPC_ARRIVED = TbId.talkbox("npc_arrived");
    public static final TbId LEAD_WAITING = TbId.talkbox("lead_waiting");
    public static final TbId LEAD_ARRIVED = TbId.talkbox("lead_arrived");
    public static final TbId FOLLOW_LOST = TbId.talkbox("follow_lost");

    public enum Kind {
        ARRIVED(NPC_ARRIVED),
        LEAD_WAITING(DirectiveSignal.LEAD_WAITING),
        LEAD_ARRIVED(DirectiveSignal.LEAD_ARRIVED),
        LEAD_GAVE_UP(null),
        FOLLOW_LOST(DirectiveSignal.FOLLOW_LOST);

        private final TbId barkEvent;

        Kind(TbId barkEvent) {
            this.barkEvent = barkEvent;
        }

        public TbId barkEvent() {
            return barkEvent;
        }
    }

    public DirectiveSignal {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(kind, "kind");
    }

    public static TbId arrivalEvent(NpcHandle npc) {
        return TbId.talkbox(NPC_ARRIVED.path() + "/" + sanitize(npc.handle()));
    }

    private static String sanitize(String handle) {
        StringBuilder out = new StringBuilder(handle.length());
        for (char c : handle.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            out.append(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '_' || c == '.' ? c : '_');
        }
        return out.length() == 0 ? "npc" : out.toString();
    }
}
