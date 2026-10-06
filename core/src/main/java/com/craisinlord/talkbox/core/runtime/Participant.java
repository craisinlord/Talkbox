package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;

public record Participant(Kind kind, TbId speaker, TbId npc, String handle) {
    public enum Kind { NPC, BLOCK, ITEM, PLAYER, NARRATOR }

    public Participant {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(speaker, "speaker");
    }

    public static Participant npc(TbId speaker, TbId npc, String handle) {
        return new Participant(Kind.NPC, speaker, npc, handle);
    }

    public static Participant block(TbId speaker, TbId npc, String handle) {
        return new Participant(Kind.BLOCK, speaker, npc, handle);
    }

    public static Participant item(TbId speaker, String handle) {
        return new Participant(Kind.ITEM, speaker, null, handle);
    }

    public static Participant player(TbId speaker, String handle) {
        return new Participant(Kind.PLAYER, speaker, null, handle);
    }

    public static Participant narrator(TbId speaker) {
        return new Participant(Kind.NARRATOR, speaker, null, null);
    }

    public Optional<TbId> npcId() {
        return Optional.ofNullable(npc);
    }
}
