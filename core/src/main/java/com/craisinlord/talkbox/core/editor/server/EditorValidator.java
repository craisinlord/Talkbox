package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

public final class EditorValidator {
    public record Verdict(List<ContentProblems.Problem> added, boolean powerful, Set<ContentKey> changed) {
        public Verdict {
            added = List.copyOf(added);
            changed = Set.copyOf(changed);
        }

        public Verdict withPowerful(boolean more) {
            return new Verdict(added, powerful || more, changed);
        }

        public boolean hasErrors() {
            return added.stream().anyMatch(problem -> problem.severity() == ContentProblems.Severity.ERROR);
        }
    }

    private final Supplier<ContentLoader> loader;

    public EditorValidator(Supplier<ContentLoader> loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    public Verdict check(ContentSnapshot before, String source, ContentKey key, String textOrNull) {
        ContentSnapshot after = ContentSnapshot.load(CandidateSource.in(before.sources(), source, key, textOrNull), loader.get(),
                AssetFiles.Found.NONE, before.memo());
        boolean powerful = PowerfulContent.changed(before.trees(), after.trees()) || losesPowerful(before, after);
        return new Verdict(added(before.problems(), after.problems()), powerful, changed(before, after));
    }

    private static boolean losesPowerful(ContentSnapshot before, ContentSnapshot after) {
        Set<ContentKey> lost = new TreeSet<>(before.content().keys());
        lost.removeAll(after.content().keys());
        return lost.stream().anyMatch(key -> !key.category().equals(ContentCategories.DIALOGUE) || PowerfulContent.isPowerful(key, before.trees().get(key)));
    }

    private static Set<ContentKey> changed(ContentSnapshot before, ContentSnapshot after) {
        Set<ContentKey> keys = new TreeSet<>(before.trees().keySet());
        keys.addAll(after.trees().keySet());
        keys.removeIf(key -> Objects.equals(before.trees().get(key), after.trees().get(key)));
        return keys;
    }

    public static List<ContentProblems.Problem> added(ContentProblems before, ContentProblems after) {
        Map<String, Integer> known = new HashMap<>();
        before.all().forEach(problem -> known.merge(problem.toString(), 1, Integer::sum));
        List<ContentProblems.Problem> added = new ArrayList<>();
        for (ContentProblems.Problem problem : after.all()) {
            if (problem.severity() == ContentProblems.Severity.INFO) {
                continue;
            }
            Integer left = known.computeIfPresent(problem.toString(), (text, count) -> count - 1);
            if (left == null || left < 0) {
                added.add(problem);
            }
        }
        return added;
    }
}
