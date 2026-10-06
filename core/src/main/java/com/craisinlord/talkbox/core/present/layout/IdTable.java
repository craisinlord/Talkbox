package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class IdTable {
    private final List<TbId> ids = new ArrayList<>();
    private final Map<TbId, Integer> indices = new HashMap<>();

    int intern(TbId id) {
        Integer existing = indices.get(id);
        if (existing != null) {
            return existing;
        }
        int index = ids.size();
        ids.add(id);
        indices.put(id, index);
        return index;
    }

    TbId get(int index) {
        return ids.get(index);
    }

    List<TbId> snapshot() {
        return List.copyOf(ids);
    }
}
