package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ModelAnimations {
    public static final String NONE = "none";

    private final Map<String, String> namedStates;
    private final Map<String, String> namedGestures;
    private final Set<String> names;
    private final Map<String, String> byLastPart = new HashMap<>();
    private final Map<String, String> states = new HashMap<>();
    private final Map<String, String> gestures = new HashMap<>();

    public ModelAnimations(NpcModelDefinition definition, Collection<String> names) {
        this(definition.animations(), definition.gestures(), names);
    }

    private ModelAnimations(Map<String, String> namedStates, Map<String, String> namedGestures, Collection<String> names) {
        this.namedStates = namedStates;
        this.namedGestures = namedGestures;
        this.names = Collections.unmodifiableSet(new TreeSet<>(names));
        for (String name : this.names) {
            byLastPart.putIfAbsent(lastPart(name), name);
        }
    }

    public static ModelAnimations unnamed(Collection<String> names) {
        return new ModelAnimations(Map.of(), Map.of(), names);
    }

    public Set<String> names() {
        return names;
    }

    public String state(String rawPose, boolean moving, boolean talking) {
        for (String wanted : ModelStates.wanted(rawPose, moving, talking)) {
            String found = states.computeIfAbsent(wanted, this::findState);
            if (!found.isEmpty()) {
                return found;
            }
        }
        return "";
    }

    public boolean has(String state) {
        return !states.computeIfAbsent(state, this::findState).isEmpty();
    }

    public String gesture(String gesture) {
        return gesture == null || gesture.isBlank() ? "" : gestures.computeIfAbsent(gesture, this::findGesture);
    }

    public String find(String name) {
        return names.contains(name) ? name : byLastPart.getOrDefault(name, "");
    }

    private String findState(String state) {
        String named = namedStates.get(state);
        return named == null ? find(state) : NONE.equals(named) ? "" : find(named);
    }

    private String findGesture(String gesture) {
        String key = gesture.trim().toLowerCase(Locale.ROOT);
        String normal = GestureCatalog.normalize(key);
        List<String> candidates = List.of(key, normal, shortName(normal));
        for (String candidate : candidates) {
            String named = namedGestures.get(candidate);
            if (named != null) {
                return NONE.equals(named) ? "" : find(named);
            }
        }
        for (String candidate : candidates) {
            String found = find(candidate);
            if (!found.isEmpty()) {
                return found;
            }
        }
        return "";
    }

    public static String shortName(String gesture) {
        int cut = Math.max(gesture.lastIndexOf(':'), gesture.lastIndexOf('/'));
        return gesture.substring(cut + 1);
    }

    private static String lastPart(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
