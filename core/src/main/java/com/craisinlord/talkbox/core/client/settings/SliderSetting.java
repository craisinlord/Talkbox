package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class SliderSetting extends SettingOption {
    public static final double EPSILON = 1e-9;

    private final double min;
    private final double max;
    private final double increment;
    private final ToDoubleFunction<ClientPreferences> getter;
    private final BiFunction<ClientPreferences.Builder, Double, ClientPreferences.Builder> setter;
    private final DoubleFunction<Label> formatter;

    public SliderSetting(String id, SettingCategory category, String fallback, String descriptionFallback,
            Predicate<ClientPreferences> available, double min, double max, double increment,
            ToDoubleFunction<ClientPreferences> getter, BiFunction<ClientPreferences.Builder, Double, ClientPreferences.Builder> setter,
            DoubleFunction<Label> formatter) {
        super(id, category, fallback, descriptionFallback, available);
        if (!(max > min) || !(increment > 0)) {
            throw new IllegalArgumentException("Slider range must be increasing with a positive increment");
        }
        this.min = min;
        this.max = max;
        this.increment = increment;
        this.getter = Objects.requireNonNull(getter, "getter");
        this.setter = Objects.requireNonNull(setter, "setter");
        this.formatter = Objects.requireNonNull(formatter, "formatter");
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double increment() {
        return increment;
    }

    public double get(ClientPreferences prefs) {
        return getter.applyAsDouble(prefs);
    }

    public ClientPreferences set(ClientPreferences prefs, double value) {
        return setter.apply(prefs.toBuilder(), snap(value)).build();
    }

    public double snap(double value) {
        if (Double.isNaN(value)) {
            return min;
        }
        double clamped = Math.max(min, Math.min(max, value));
        double steps = Math.round((clamped - min) / increment);
        return Math.max(min, Math.min(max, min + steps * increment));
    }

    public double fraction(ClientPreferences prefs) {
        double value = Math.max(min, Math.min(max, get(prefs)));
        return (value - min) / (max - min);
    }

    public ClientPreferences withFraction(ClientPreferences prefs, double fraction) {
        double clamped = Double.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
        return set(prefs, min + clamped * (max - min));
    }

    @Override
    public Kind kind() {
        return Kind.SLIDER;
    }

    @Override
    public Label value(ClientPreferences prefs) {
        return formatter.apply(get(prefs));
    }

    @Override
    public ClientPreferences step(ClientPreferences prefs, int direction) {
        double current = snap(get(prefs));
        int delta = direction < 0 ? -1 : direction > 0 ? 1 : 0;
        return set(prefs, current + delta * increment);
    }

    @Override
    public ClientPreferences activate(ClientPreferences prefs) {
        return prefs;
    }

    @Override
    public ClientPreferences reset(ClientPreferences prefs) {
        return setter.apply(prefs.toBuilder(), get(ClientPreferences.DEFAULTS)).build();
    }

    @Override
    public boolean isDefault(ClientPreferences prefs) {
        return Math.abs(get(prefs) - get(ClientPreferences.DEFAULTS)) < EPSILON;
    }
}
