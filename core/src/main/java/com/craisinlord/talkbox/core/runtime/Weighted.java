package com.craisinlord.talkbox.core.runtime;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

final class Weighted {
    private Weighted() {}

    record Pick<T>(T item, long roll) {}

    static <T> Pick<T> pick(List<T> items, ToIntFunction<T> weight, RandomGenerator random) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Nothing to pick from");
        }
        long total = 0;
        for (T item : items) {
            total += Math.max(0, weight.applyAsInt(item));
        }
        if (total <= 0) {
            int index = random.nextInt(items.size());
            return new Pick<>(items.get(index), index);
        }
        long roll = random.nextLong(total);
        long cursor = roll;
        for (T item : items) {
            cursor -= Math.max(0, weight.applyAsInt(item));
            if (cursor < 0) {
                return new Pick<>(item, roll);
            }
        }
        return new Pick<>(items.get(items.size() - 1), roll);
    }
}
