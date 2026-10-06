package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

public final class ChoiceSetting<T> extends SettingOption {
    public interface NoteRule<T> {
        Optional<Label> note(T value, SyncedServerSettings server);
    }

    private final List<T> values;
    private final Function<ClientPreferences, T> getter;
    private final BiFunction<ClientPreferences.Builder, T, ClientPreferences.Builder> setter;
    private final Function<T, Label> labeler;
    private final NoteRule<T> noteRule;

    public ChoiceSetting(String id, SettingCategory category, String fallback, String descriptionFallback, List<T> values,
            Function<ClientPreferences, T> getter, BiFunction<ClientPreferences.Builder, T, ClientPreferences.Builder> setter,
            Function<T, Label> labeler) {
        this(id, category, fallback, descriptionFallback, values, getter, setter, labeler, (value, server) -> Optional.empty());
    }

    public ChoiceSetting(String id, SettingCategory category, String fallback, String descriptionFallback, Predicate<ClientPreferences> available,
            List<T> values, Function<ClientPreferences, T> getter,
            BiFunction<ClientPreferences.Builder, T, ClientPreferences.Builder> setter, Function<T, Label> labeler) {
        this(id, category, fallback, descriptionFallback, available, values, getter, setter, labeler, (value, server) -> Optional.empty());
    }

    public ChoiceSetting(String id, SettingCategory category, String fallback, String descriptionFallback, List<T> values,
            Function<ClientPreferences, T> getter, BiFunction<ClientPreferences.Builder, T, ClientPreferences.Builder> setter,
            Function<T, Label> labeler, NoteRule<T> noteRule) {
        this(id, category, fallback, descriptionFallback, prefs -> true, values, getter, setter, labeler, noteRule);
    }

    private ChoiceSetting(String id, SettingCategory category, String fallback, String descriptionFallback, Predicate<ClientPreferences> available,
            List<T> values, Function<ClientPreferences, T> getter,
            BiFunction<ClientPreferences.Builder, T, ClientPreferences.Builder> setter, Function<T, Label> labeler, NoteRule<T> noteRule) {
        super(id, category, fallback, descriptionFallback, available);
        if (values.isEmpty()) {
            throw new IllegalArgumentException("A choice needs at least one value");
        }
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
        this.getter = Objects.requireNonNull(getter, "getter");
        this.setter = Objects.requireNonNull(setter, "setter");
        this.labeler = Objects.requireNonNull(labeler, "labeler");
        this.noteRule = Objects.requireNonNull(noteRule, "noteRule");
    }

    public List<T> values() {
        return values;
    }

    public T get(ClientPreferences prefs) {
        return getter.apply(prefs);
    }

    public ClientPreferences set(ClientPreferences prefs, T value) {
        return setter.apply(prefs.toBuilder(), value).build();
    }

    public Label label(int index) {
        return labeler.apply(values.get(index));
    }

    ClientPreferences choose(ClientPreferences prefs, int index) {
        return set(prefs, values.get(index));
    }

    public int index(ClientPreferences prefs) {
        return values.indexOf(get(prefs));
    }

    @Override
    public Kind kind() {
        return Kind.CHOICE;
    }

    @Override
    public Label value(ClientPreferences prefs) {
        return labeler.apply(get(prefs));
    }

    @Override
    public Optional<Label> note(ClientPreferences prefs, SyncedServerSettings server) {
        return noteRule.note(get(prefs), server);
    }

    @Override
    public ClientPreferences step(ClientPreferences prefs, int direction) {
        int index = index(prefs);
        int size = values.size();
        int delta = direction < 0 ? -1 : 1;
        int next = index < 0 ? (delta < 0 ? size - 1 : 0) : Math.floorMod(index + delta, size);
        return set(prefs, values.get(next));
    }

    @Override
    public ClientPreferences reset(ClientPreferences prefs) {
        return set(prefs, get(ClientPreferences.DEFAULTS));
    }

    @Override
    public boolean isDefault(ClientPreferences prefs) {
        return Objects.equals(get(prefs), get(ClientPreferences.DEFAULTS));
    }
}
