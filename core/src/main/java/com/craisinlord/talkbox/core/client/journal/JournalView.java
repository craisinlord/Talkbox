package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Optional;

public interface JournalView {
    List<JournalQuest> entries();

    List<JournalQuest> tracked();

    Optional<JournalQuest> find(TbId questId);

    int size();

    int revision();

    default List<RelationshipEntry> relationships() {
        return List.of();
    }

    default List<RelationshipEntry> factions() {
        return List.of();
    }
}
