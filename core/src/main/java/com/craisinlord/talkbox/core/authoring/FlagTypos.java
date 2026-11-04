package com.craisinlord.talkbox.core.authoring;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FlagTypos {
    public record Typo(String read, String suggestion, RawRefs.Use use) {}

    private record Flag(String full, String name) {}

    private static final int SHORT_NAME = 6;

    private FlagTypos() {}

    public static List<Typo> find(RawRefs refs) {
        List<Typo> typos = new ArrayList<>();
        Map<String, List<Flag>> setByScope = new HashMap<>();
        for (String set : refs.sets().keySet()) {
            setByScope.computeIfAbsent(scope(set), scope -> new ArrayList<>()).add(new Flag(set, name(set)));
        }
        for (String read : refs.readNeverSet()) {
            String best = closest(name(read), setByScope.getOrDefault(scope(read), List.of()));
            if (best != null) {
                for (RawRefs.Use use : refs.reads().get(read)) {
                    typos.add(new Typo(read, best, use));
                }
            }
        }
        return typos;
    }

    private static String closest(String name, List<Flag> candidates) {
        String best = null;
        int allowed = allowed(name);
        int bestDistance = allowed + 1;
        for (Flag candidate : candidates) {
            if (Math.abs(candidate.name().length() - name.length()) > allowed) {
                continue;
            }
            int distance = distance(name, candidate.name());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate.full();
            }
        }
        return best;
    }

    static int allowed(String name) {
        return name.length() < SHORT_NAME ? 1 : 2;
    }

    static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    private static String scope(String flag) {
        int dot = flag.indexOf('.');
        return dot < 0 ? "" : flag.substring(0, dot);
    }

    private static String name(String flag) {
        int dot = flag.indexOf('.');
        return dot < 0 ? flag : flag.substring(dot + 1);
    }
}
