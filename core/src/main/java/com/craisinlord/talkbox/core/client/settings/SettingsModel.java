package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SettingsModel {
    public record Section(SettingCategory category, List<SettingOption> options) {
        public Section {
            Objects.requireNonNull(category, "category");
            options = List.copyOf(options);
        }
    }

    private final List<SettingOption> options;
    private final List<Section> sections;
    private ClientPreferences original;
    private ClientPreferences draft;
    private int selected;

    public SettingsModel(List<SettingOption> options, ClientPreferences current) {
        this.options = List.copyOf(options);
        if (this.options.isEmpty()) {
            throw new IllegalArgumentException("Settings need at least one option");
        }
        this.original = Objects.requireNonNull(current, "current");
        this.draft = current;
        this.sections = group(this.options);
    }

    public List<SettingOption> options() {
        return options;
    }

    public List<Section> sections() {
        return sections;
    }

    public ClientPreferences draft() {
        return draft;
    }

    public ClientPreferences original() {
        return original;
    }

    public boolean dirty() {
        return !draft.equals(original);
    }

    public int selectedIndex() {
        return selected;
    }

    public SettingOption selected() {
        return options.get(selected);
    }

    public int indexOf(SettingOption option) {
        return options.indexOf(option);
    }

    public boolean isAvailable(SettingOption option) {
        return option.available(draft);
    }

    public void select(int index) {
        if (index >= 0 && index < options.size()) {
            selected = index;
        }
    }

    public void moveSelection(int delta) {
        if (delta == 0) {
            return;
        }
        int step = delta < 0 ? -1 : 1;
        int size = options.size();
        int index = selected;
        for (int tries = 0; tries < size; tries++) {
            index = Math.floorMod(index + step, size);
            if (options.get(index).available(draft)) {
                selected = index;
                return;
            }
        }
    }

    public boolean adjust(int direction) {
        return adjust(selected(), direction);
    }

    public boolean adjust(SettingOption option, int direction) {
        if (!option.available(draft)) {
            return false;
        }
        return replace(option.step(draft, direction));
    }

    public boolean activate() {
        return activate(selected());
    }

    public boolean activate(SettingOption option) {
        if (!option.available(draft)) {
            return false;
        }
        return replace(option.activate(draft));
    }

    public boolean setFraction(SliderSetting option, double fraction) {
        if (!option.available(draft)) {
            return false;
        }
        return replace(option.withFraction(draft, fraction));
    }

    boolean choose(ChoiceSetting<?> option, int index) {
        return option.available(draft) && replace(option.choose(draft, index));
    }

    void restore(ClientPreferences preferences) {
        draft = preferences;
    }

    public boolean reset(SettingOption option) {
        return replace(option.reset(draft));
    }

    public boolean resetAll() {
        ClientPreferences next = draft;
        for (SettingOption option : options) {
            next = option.reset(next);
        }
        return replace(next);
    }

    public void revert() {
        draft = original;
    }

    public ClientPreferences commit() {
        original = draft;
        return draft;
    }

    public boolean control(ControllerAction action) {
        switch (action) {
            case UP -> {
                moveSelection(-1);
                return true;
            }
            case DOWN -> {
                moveSelection(1);
                return true;
            }
            case LEFT -> {
                return adjust(-1);
            }
            case RIGHT -> {
                return adjust(1);
            }
            case ADVANCE -> {
                return activate();
            }
            case SECONDARY -> {
                return reset(selected());
            }
            default -> {
                return false;
            }
        }
    }

    private boolean replace(ClientPreferences next) {
        if (next.equals(draft)) {
            return false;
        }
        draft = next;
        if (!selected().available(draft)) {
            moveSelection(-1);
        }
        return true;
    }

    private static List<Section> group(List<SettingOption> options) {
        Map<SettingCategory, List<SettingOption>> byCategory = new LinkedHashMap<>();
        for (SettingCategory category : SettingCategory.values()) {
            byCategory.put(category, new ArrayList<>());
        }
        for (SettingOption option : options) {
            byCategory.get(option.category()).add(option);
        }
        List<Section> result = new ArrayList<>();
        byCategory.forEach((category, list) -> {
            if (!list.isEmpty()) {
                result.add(new Section(category, list));
            }
        });
        return List.copyOf(result);
    }
}
