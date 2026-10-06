package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class ToggleSetting extends SettingOption {
    public static final Label ON = Label.of("talkbox.settings.value.on", "On");
    public static final Label OFF = Label.of("talkbox.settings.value.off", "Off");

    private final Predicate<ClientPreferences> getter;
    private final BiFunction<ClientPreferences.Builder, Boolean, ClientPreferences.Builder> setter;

    public ToggleSetting(String id, SettingCategory category, String fallback, String descriptionFallback,
            Predicate<ClientPreferences> getter, BiFunction<ClientPreferences.Builder, Boolean, ClientPreferences.Builder> setter) {
        this(id, category, fallback, descriptionFallback, prefs -> true, getter, setter);
    }

    public ToggleSetting(String id, SettingCategory category, String fallback, String descriptionFallback,
            Predicate<ClientPreferences> available, Predicate<ClientPreferences> getter,
            BiFunction<ClientPreferences.Builder, Boolean, ClientPreferences.Builder> setter) {
        super(id, category, fallback, descriptionFallback, available);
        this.getter = Objects.requireNonNull(getter, "getter");
        this.setter = Objects.requireNonNull(setter, "setter");
    }

    public boolean get(ClientPreferences prefs) {
        return getter.test(prefs);
    }

    public ClientPreferences set(ClientPreferences prefs, boolean value) {
        return setter.apply(prefs.toBuilder(), value).build();
    }

    @Override
    public Kind kind() {
        return Kind.TOGGLE;
    }

    @Override
    public Label value(ClientPreferences prefs) {
        return get(prefs) ? ON : OFF;
    }

    @Override
    public ClientPreferences step(ClientPreferences prefs, int direction) {
        return set(prefs, !get(prefs));
    }

    @Override
    public ClientPreferences reset(ClientPreferences prefs) {
        return set(prefs, get(ClientPreferences.DEFAULTS));
    }

    @Override
    public boolean isDefault(ClientPreferences prefs) {
        return get(prefs) == get(ClientPreferences.DEFAULTS);
    }
}
