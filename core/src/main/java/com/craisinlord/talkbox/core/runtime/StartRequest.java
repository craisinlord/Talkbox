package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record StartRequest(UUID player, TbId dialogue, String node, List<Participant> participants, TriggerKind trigger) {
    public StartRequest {
        Objects.requireNonNull(player, "player");
        participants = participants == null ? List.of() : List.copyOf(participants);
        trigger = trigger == null ? TriggerKind.API : trigger;
    }

    public static StartRequest forDialogue(UUID player, TbId dialogue, TriggerKind trigger, Participant... participants) {
        return new StartRequest(player, Objects.requireNonNull(dialogue, "dialogue"), null, List.of(participants), trigger);
    }

    public static StartRequest forNpc(UUID player, TriggerKind trigger, Participant... participants) {
        return new StartRequest(player, null, null, List.of(participants), trigger);
    }

    public StartRequest atNode(String startNode) {
        return new StartRequest(player, dialogue, startNode, participants, trigger);
    }

    public Optional<TbId> dialogueId() {
        return Optional.ofNullable(dialogue);
    }

    public Optional<String> startNode() {
        return Optional.ofNullable(node);
    }
}
