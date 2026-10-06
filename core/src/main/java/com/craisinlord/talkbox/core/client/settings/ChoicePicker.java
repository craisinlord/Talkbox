package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.config.ClientPreferences;

public final class ChoicePicker {
    public static final int MIN_VALUES = 8;

    private final SettingsModel model;
    private final ChoiceSetting<?> setting;
    private final ClientPreferences before;
    private final int columns;
    private int topRow;
    private boolean open = true;

    private ChoicePicker(SettingsModel model, ChoiceSetting<?> setting, int columns) {
        this.model = model;
        this.setting = setting;
        this.before = model.draft();
        this.columns = columns;
    }

    public static boolean canPick(SettingOption option) {
        return option instanceof ChoiceSetting<?> choice && choice.values().size() >= MIN_VALUES;
    }

    public static ChoicePicker open(SettingsModel model, SettingOption option, int columns) {
        return canPick(option) && model.isAvailable(option) ? new ChoicePicker(model, (ChoiceSetting<?>) option, Math.max(1, columns)) : null;
    }

    public boolean isOpen() {
        return open;
    }

    public int size() {
        return setting.values().size();
    }

    public int rows() {
        return (size() + columns - 1) / columns;
    }

    public int columns() {
        return columns;
    }

    public int selected() {
        return setting.index(model.draft());
    }

    public Label label(int index) {
        return setting.label(index);
    }

    public int topRow() {
        return topRow;
    }

    public void select(int index) {
        if (index >= 0 && index < size()) {
            model.choose(setting, index);
        }
    }

    public void scroll(int rows, int visibleRows) {
        topRow = Math.max(0, Math.min(topRow + rows, Math.max(0, rows() - visibleRows)));
    }

    public void showSelected(int visibleRows) {
        int row = Math.max(0, selected()) / columns;
        if (row < topRow) {
            topRow = row;
        } else if (row >= topRow + visibleRows) {
            topRow = row - visibleRows + 1;
        }
        scroll(0, visibleRows);
    }

    public void close() {
        open = false;
    }

    public void cancel() {
        model.restore(before);
        close();
    }

    public void control(ControllerAction action, int visibleRows) {
        switch (action) {
            case UP -> move(-columns);
            case DOWN -> move(columns);
            case LEFT -> move(-1);
            case RIGHT -> move(1);
            case ADVANCE -> close();
            case BACK -> cancel();
            default -> {
                return;
            }
        }
        showSelected(visibleRows);
    }

    private void move(int delta) {
        int current = selected();
        int next = current < 0 ? 0 : current + delta;
        if (next >= 0 && next < size()) {
            select(next);
        } else if (delta > 1 && current / columns < rows() - 1) {
            select(size() - 1);
        }
    }
}
