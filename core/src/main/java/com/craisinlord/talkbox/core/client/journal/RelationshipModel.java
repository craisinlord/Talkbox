package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RelationshipModel {
    private static final Comparator<RelationshipEntry> ORDER = Comparator
            .comparing(RelationshipEntry::name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(RelationshipEntry::id);

    private final Map<String, RelationshipEntry> entries = new LinkedHashMap<>();
    private List<RelationshipEntry> npcs = List.of();
    private List<RelationshipEntry> factions = List.of();
    private int revision;

    public boolean apply(RelationshipSync sync) {
        boolean changed = false;
        if (sync.replaceAll() && !entries.isEmpty()) {
            entries.clear();
            changed = true;
        }
        for (RelationshipSync.Entry entry : sync.entries()) {
            String key = key(entry.kind(), entry);
            if (entry.removed()) {
                changed |= entries.remove(key) != null;
            } else {
                RelationshipEntry next = RelationshipEntry.from(entry);
                changed |= !next.equals(entries.put(key, next));
            }
        }
        if (changed || sync.replaceAll()) {
            rebuild();
        }
        return changed;
    }

    public void clear() {
        if (!entries.isEmpty()) {
            entries.clear();
            rebuild();
        }
    }

    public List<RelationshipEntry> npcs() {
        return npcs;
    }

    public List<RelationshipEntry> factions() {
        return factions;
    }

    public int size() {
        return entries.size();
    }

    public int revision() {
        return revision;
    }

    private void rebuild() {
        List<RelationshipEntry> people = new ArrayList<>();
        List<RelationshipEntry> groups = new ArrayList<>();
        for (RelationshipEntry entry : entries.values()) {
            (entry.isNpc() ? people : groups).add(entry);
        }
        people.sort(ORDER);
        groups.sort(ORDER);
        npcs = List.copyOf(people);
        factions = List.copyOf(groups);
        revision++;
    }

    private static String key(RelationshipSync.Kind kind, RelationshipSync.Entry entry) {
        return kind.name() + "|" + entry.id();
    }
}
