package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.List;

final class ChoiceMenu {
    private final List<ChoiceView> options;
    private final LayoutCache[] layouts;
    private final int timeoutTicks;
    private int remainingTicks;
    private int selected;

    ChoiceMenu(List<ChoiceView> options, int timeoutTicks) {
        this.options = List.copyOf(options);
        this.layouts = new LayoutCache[this.options.size()];
        this.timeoutTicks = Math.max(0, timeoutTicks);
        this.remainingTicks = this.timeoutTicks;
        this.selected = firstSelectable();
    }

    List<ChoiceView> options() {
        return options;
    }

    int selected() {
        return selected;
    }

    boolean isSelectable(int index) {
        return index >= 0 && index < options.size() && options.get(index).selectable();
    }

    boolean select(int index) {
        if (!isSelectable(index)) {
            return false;
        }
        selected = index;
        return true;
    }

    void move(int delta) {
        int count = options.size();
        if (count == 0 || delta == 0) {
            return;
        }
        int step = delta > 0 ? 1 : -1;
        int current = selected;
        for (int moved = 0; moved < Math.abs(delta); moved++) {
            for (int offset = 1; offset <= count; offset++) {
                int candidate = Math.floorMod(current + step * offset, count);
                if (isSelectable(candidate)) {
                    current = candidate;
                    break;
                }
            }
        }
        selected = current;
    }

    void tick() {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    int timeoutTicks() {
        return timeoutTicks;
    }

    int remainingTicks() {
        return remainingTicks;
    }

    float timeoutFraction() {
        return timeoutTicks == 0 ? 0f : remainingTicks / (float) timeoutTicks;
    }

    int colorFor(int index, ThemeDefinition.ChoiceColors colors) {
        ChoiceView option = options.get(index);
        if (option.locked()) {
            return colors.locked();
        }
        if (index == selected) {
            return colors.hover();
        }
        return option.dimmed() ? colors.dimmed() : colors.normal();
    }

    TextLayout layout(int index, LayoutOptions layoutOptions, ColorResolver colors, GlyphMetrics metrics) {
        if (layouts[index] == null) {
            layouts[index] = new LayoutCache();
        }
        return layouts[index].get(options.get(index).text(), layoutOptions, colors, metrics);
    }

    private int firstSelectable() {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).selectable()) {
                return i;
            }
        }
        return 0;
    }
}
