package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Optional;

public record Participants(List<Participant> all) {
    public static final TbId NARRATOR_SPEAKER = TbId.talkbox("narrator");
    private static final Participants EMPTY = new Participants(List.of());

    public Participants {
        all = all == null ? List.of() : List.copyOf(all);
    }

    public static Participants of(List<Participant> participants) {
        return new Participants(participants);
    }

    public static Participants empty() {
        return EMPTY;
    }

    public Optional<Participant> primaryNpc() {
        return all.stream().filter(p -> p.npc() != null).findFirst();
    }

    public Optional<TbId> primaryNpcId() {
        return primaryNpc().map(Participant::npc);
    }

    public TbId fallbackSpeaker() {
        return all.stream()
                .filter(p -> p.kind() != Participant.Kind.PLAYER)
                .map(Participant::speaker)
                .findFirst()
                .orElse(NARRATOR_SPEAKER);
    }

    public boolean isEmpty() {
        return all.isEmpty();
    }
}
