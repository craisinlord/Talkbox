package com.craisinlord.talkbox.core.team;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.store.VariableStore;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TeamVariables {
    private TeamVariables() {}

    public static boolean merge(VariableStore from, String fromTeam, VariableStore to, String toTeam) {
        boolean changed = false;
        for (Map.Entry<String, Value> entry : owned(from, fromTeam).entrySet()) {
            String key = Teams.key(toTeam, entry.getKey());
            Value current = to.find(key).orElse(null);
            Value merged = merge(current, entry.getValue());
            if (!merged.equals(current)) {
                to.set(key, merged);
                changed = true;
            }
        }
        return changed;
    }

    public static void clear(VariableStore store, String team) {
        owned(store, team).keySet().forEach(name -> store.remove(Teams.key(team, name)));
    }

    public static void dropUnchanged(VariableStore store, String team, Map<String, Value> known) {
        known.forEach((name, value) -> {
            String key = Teams.key(team, name);
            if (store.find(key).filter(value::equals).isPresent()) {
                store.remove(key);
            }
        });
    }

    static Value merge(Value current, Value incoming) {
        if (current == null) {
            return incoming;
        }
        if (current instanceof Value.Bool && incoming instanceof Value.Bool) {
            return Value.of(current.asBoolean() || incoming.asBoolean());
        }
        if (current instanceof Value.Num && incoming instanceof Value.Num) {
            return Value.of(Math.max(current.asNumber(), incoming.asNumber()));
        }
        return current;
    }

    public static Map<String, Value> owned(VariableStore store, String team) {
        String prefix = Teams.key(team, "");
        Map<String, Value> found = new LinkedHashMap<>();
        store.view().forEach((key, value) -> {
            if (key.startsWith(prefix)) {
                found.put(key.substring(prefix.length()), value);
            }
        });
        return found;
    }
}
