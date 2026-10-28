package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public interface QuestLookup {
    QuestLookup EMPTY = of(java.util.List.of());

    Optional<QuestDefinition> quest(TbId id);

    Collection<QuestDefinition> quests();

    static QuestLookup of(Collection<QuestDefinition> definitions) {
        Map<TbId, QuestDefinition> map = new LinkedHashMap<>();
        for (QuestDefinition definition : definitions) {
            map.put(definition.id(), definition);
        }
        Map<TbId, QuestDefinition> view = Collections.unmodifiableMap(map);
        return new QuestLookup() {
            @Override
            public Optional<QuestDefinition> quest(TbId id) {
                return Optional.ofNullable(view.get(id));
            }

            @Override
            public Collection<QuestDefinition> quests() {
                return view.values();
            }
        };
    }
}
