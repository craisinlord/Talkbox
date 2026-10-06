package com.craisinlord.talkbox.core.client.wand;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.OpenNpcPicker;
import com.craisinlord.talkbox.core.net.message.PickNpc;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class NpcPickerModel {
    public static final long DOUBLE_CLICK_MS = 400L;

    private final OpenNpcPicker source;
    private List<OpenNpcPicker.Entry> rows;
    private String query = "";
    private TbId selected;
    private TbId clicked;
    private long clickedMs;

    public NpcPickerModel(OpenNpcPicker source) {
        this.source = Objects.requireNonNull(source, "source");
        rows = source.entries();
        selected = source.current() != null && indexOf(source.current()) >= 0 ? source.current() : rows.isEmpty() ? null : rows.get(0).id();
    }

    public WandTarget target() {
        return source.target();
    }

    public String label() {
        return source.label();
    }

    public TbId current() {
        return source.current();
    }

    public int hiddenByLimit() {
        return source.total() - source.entries().size();
    }

    public boolean noContent() {
        return source.entries().isEmpty();
    }

    public List<OpenNpcPicker.Entry> rows() {
        return rows;
    }

    public void search(String text) {
        String next = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (next.equals(query)) {
            return;
        }
        query = next;
        String[] words = next.isEmpty() ? new String[0] : next.split("\\s+");
        rows = source.entries().stream().filter(entry -> matches(entry, words)).toList();
        if (indexOf(selected) < 0) {
            selected = rows.isEmpty() ? null : rows.get(0).id();
        }
        clicked = null;
    }

    public int selectedIndex() {
        return indexOf(selected);
    }

    public void move(int delta) {
        if (!rows.isEmpty()) {
            int from = Math.max(0, selectedIndex());
            selected = rows.get(Math.max(0, Math.min(rows.size() - 1, from + delta))).id();
        }
    }

    public boolean click(int index, long nowMs) {
        if (index < 0 || index >= rows.size()) {
            return false;
        }
        selected = rows.get(index).id();
        boolean twice = selected.equals(clicked) && nowMs - clickedMs <= DOUBLE_CLICK_MS;
        clicked = twice ? null : selected;
        clickedMs = nowMs;
        return twice;
    }

    public boolean canApply() {
        return selectedIndex() >= 0 && !selected.equals(source.current());
    }

    public boolean canClear() {
        return source.current() != null;
    }

    public boolean canSetWand() {
        return !source.target().isWand() && selectedIndex() >= 0;
    }

    public Optional<PickNpc> apply() {
        return canApply() ? Optional.of(new PickNpc(source.target(), selected)) : Optional.empty();
    }

    public Optional<PickNpc> clear() {
        return canClear() ? Optional.of(new PickNpc(source.target(), null)) : Optional.empty();
    }

    public Optional<PickNpc> setWand() {
        return canSetWand() ? Optional.of(new PickNpc(WandTarget.WAND, selected)) : Optional.empty();
    }

    private int indexOf(TbId id) {
        for (int i = 0; id != null && i < rows.size(); i++) {
            if (rows.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean matches(OpenNpcPicker.Entry entry, String[] words) {
        String text = (entry.id() + " " + entry.name()).toLowerCase(Locale.ROOT);
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
