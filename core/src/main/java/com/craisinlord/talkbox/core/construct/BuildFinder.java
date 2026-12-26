package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.logic.BuildAction;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class BuildFinder {
    private static final String OWN_PACKAGE = "com.craisinlord.talkbox.";

    private final Map<Class<?>, List<Field>> fields = new HashMap<>();

    public List<BuildRequest> in(Object content) {
        List<BuildRequest> found = new ArrayList<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Object> open = new ArrayDeque<>();
        add(open, content);
        while (!open.isEmpty()) {
            Object next = open.pop();
            if (!seen.add(next)) {
                continue;
            }
            if (next instanceof BuildAction action) {
                found.add(action.request());
            } else if (next instanceof Collection<?> all) {
                all.forEach(value -> add(open, value));
            } else if (next instanceof Map<?, ?> map) {
                map.values().forEach(value -> add(open, value));
            } else if (next instanceof Optional<?> optional) {
                optional.ifPresent(value -> add(open, value));
            } else if (next.getClass().isArray()) {
                for (int i = 0; !next.getClass().getComponentType().isPrimitive() && i < Array.getLength(next); i++) {
                    add(open, Array.get(next, i));
                }
            } else if (next.getClass().getName().startsWith(OWN_PACKAGE)) {
                for (Field field : fields.computeIfAbsent(next.getClass(), BuildFinder::fields)) {
                    try {
                        add(open, field.get(next));
                    } catch (IllegalAccessException e) {
                        continue;
                    }
                }
            }
        }
        return found;
    }

    private static void add(Deque<Object> open, Object value) {
        if (value != null && !(value instanceof String) && !(value instanceof Number) && !(value instanceof Boolean) && !(value instanceof Enum<?>)
                && !(value instanceof TbId)) {
            open.push(value);
        }
    }

    private static List<Field> fields(Class<?> type) {
        List<Field> found = new ArrayList<>();
        for (Class<?> current = type; current != null && current.getName().startsWith(OWN_PACKAGE); current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    found.add(field);
                } catch (RuntimeException e) {
                    continue;
                }
            }
        }
        return found;
    }
}
