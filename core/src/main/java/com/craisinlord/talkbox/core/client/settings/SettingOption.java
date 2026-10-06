package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public abstract class SettingOption {
    public enum Kind { TOGGLE, CHOICE, SLIDER }

    private final String id;
    private final SettingCategory category;
    private final Label label;
    private final Label description;
    private final Predicate<ClientPreferences> available;

    protected SettingOption(String id, SettingCategory category, String fallback, String descriptionFallback,
            Predicate<ClientPreferences> available) {
        this.id = Objects.requireNonNull(id, "id");
        this.category = Objects.requireNonNull(category, "category");
        this.label = Label.of("talkbox.settings." + id, fallback);
        this.description = Label.of("talkbox.settings." + id + ".description", descriptionFallback);
        this.available = Objects.requireNonNull(available, "available");
    }

    public String id() {
        return id;
    }

    public SettingCategory category() {
        return category;
    }

    public Label label() {
        return label;
    }

    public Label description() {
        return description;
    }

    public boolean available(ClientPreferences prefs) {
        return available.test(prefs);
    }

    public Optional<Label> note(ClientPreferences prefs, SyncedServerSettings server) {
        return Optional.empty();
    }

    public abstract Kind kind();

    public abstract Label value(ClientPreferences prefs);

    public abstract ClientPreferences step(ClientPreferences prefs, int direction);

    public abstract ClientPreferences reset(ClientPreferences prefs);

    public abstract boolean isDefault(ClientPreferences prefs);

    public ClientPreferences activate(ClientPreferences prefs) {
        return step(prefs, 1);
    }
}
