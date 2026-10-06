package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.load.ContentIndex;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class DialogueGraphs {
    private DialogueGraphs() {}

    public static Optional<Set<String>> unreachableNodes(DialogueDefinition dialogue, ContentIndex index) {
        return Optional.ofNullable(new GraphCheck(dialogue).unreachable(index)).map(set -> Collections.unmodifiableSet(new LinkedHashSet<>(set)));
    }

    public static List<List<String>> loopsWithoutExit(DialogueDefinition dialogue) {
        return List.copyOf(new GraphCheck(dialogue).trappedLoops());
    }
}
