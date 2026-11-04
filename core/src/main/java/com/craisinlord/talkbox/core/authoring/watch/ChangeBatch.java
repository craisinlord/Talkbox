package com.craisinlord.talkbox.core.authoring.watch;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public record ChangeBatch(List<ContentChange> changes) {
    private static final int DESCRIBED = 3;

    public ChangeBatch {
        changes = List.copyOf(changes);
    }

    public List<ContentChange> files() {
        return changes.stream().filter(change -> !change.structural()).toList();
    }

    public boolean structural() {
        return changes.stream().anyMatch(ContentChange::structural);
    }

    public Set<String> categories() {
        Set<String> categories = new TreeSet<>();
        for (ContentChange change : files()) {
            categories.add(change.category());
        }
        return categories;
    }

    public List<ContentChange> datapackFiles() {
        return files().stream().filter(change -> change.root().isDatapacks()).toList();
    }

    public boolean structuralInDatapacks() {
        return changes.stream().anyMatch(change -> change.structural() && change.root().isDatapacks());
    }

    public String describe() {
        List<ContentChange> files = files();
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(DESCRIBED, files.size()); i++) {
            parts.add(files.get(i).describe());
        }
        if (files.size() > DESCRIBED) {
            parts.add((files.size() - DESCRIBED) + " more");
        }
        if (files.isEmpty() && structural()) {
            parts.add("folder changes");
        }
        return String.join(", ", parts);
    }
}
