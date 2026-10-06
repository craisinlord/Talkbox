package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.load.parse.StableKeys;
import java.util.List;
import java.util.Optional;

final class KeyMatch {
    private KeyMatch() {}

    static Optional<String> find(List<String> before, List<String> after, String key) {
        if (key == null) {
            return Optional.empty();
        }
        Optional<String> inPlace = inPlace(before, after, key);
        if (after.contains(key)) {
            return inPlace.filter(found -> !before.contains(found) && base(found).equals(base(key))).or(() -> Optional.of(key));
        }
        return inPlace;
    }

    private static Optional<String> inPlace(List<String> before, List<String> after, String key) {
        int index = before.indexOf(key);
        if (index < 0) {
            return Optional.empty();
        }
        int earlier = index - 1;
        while (earlier >= 0 && !after.contains(before.get(earlier))) {
            earlier--;
        }
        int later = index + 1;
        while (later < before.size() && !after.contains(before.get(later))) {
            later++;
        }
        int from = earlier < 0 ? 0 : after.indexOf(before.get(earlier)) + 1;
        int to = later == before.size() ? after.size() : after.indexOf(before.get(later));
        int place = from + index - earlier - 1;
        return place < to ? Optional.of(after.get(place)) : Optional.empty();
    }

    private static String base(String key) {
        int dash = key.startsWith(StableKeys.PREFIX) ? key.lastIndexOf('-') : -1;
        return dash < 0 ? key : key.substring(0, dash);
    }
}
