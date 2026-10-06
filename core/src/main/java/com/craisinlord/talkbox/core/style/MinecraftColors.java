package com.craisinlord.talkbox.core.style;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

public final class MinecraftColors {
    private static final Map<String, Integer> BY_NAME = buildTable();

    private MinecraftColors() {}

    public static OptionalInt byName(String name) {
        if (name == null) {
            return OptionalInt.empty();
        }
        Integer color = BY_NAME.get(name.toLowerCase(Locale.ROOT));
        return color == null ? OptionalInt.empty() : OptionalInt.of(color);
    }

    public static Set<String> names() {
        return BY_NAME.keySet();
    }

    private static Map<String, Integer> buildTable() {
        Map<String, Integer> table = new LinkedHashMap<>();
        table.put("black", 0xFF000000);
        table.put("dark_blue", 0xFF0000AA);
        table.put("dark_green", 0xFF00AA00);
        table.put("dark_aqua", 0xFF00AAAA);
        table.put("dark_red", 0xFFAA0000);
        table.put("dark_purple", 0xFFAA00AA);
        table.put("gold", 0xFFFFAA00);
        table.put("gray", 0xFFAAAAAA);
        table.put("dark_gray", 0xFF555555);
        table.put("blue", 0xFF5555FF);
        table.put("green", 0xFF55FF55);
        table.put("aqua", 0xFF55FFFF);
        table.put("red", 0xFFFF5555);
        table.put("light_purple", 0xFFFF55FF);
        table.put("yellow", 0xFFFFFF55);
        table.put("white", 0xFFFFFFFF);
        table.put("grey", 0xFFAAAAAA);
        table.put("dark_grey", 0xFF555555);
        return Map.copyOf(table);
    }
}
