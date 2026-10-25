package com.craisinlord.talkbox.core.relationship.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;

public record RelationshipSync(boolean replaceAll, List<Entry> entries, List<Toast> toasts) {
    public static final int MAX_ENTRIES = 128;
    public static final int MAX_TOASTS = 8;
    public static final int MAX_TICKS = 32;
    public static final int MAX_NAME_CHARS = NetLimits.MAX_NAME_CHARS;
    public static final int MAX_TITLE_CHARS = 256;
    public static final int MAX_TIER_CHARS = 64;
    public static final int MAX_KEY_CHARS = NetLimits.MAX_TRANSLATE_KEY_CHARS;

    public enum Kind { NPC, FACTION }

    public record Entry(
            Kind kind,
            TbId id,
            boolean removed,
            String name,
            String title,
            String tierId,
            String tierName,
            int tierIndex,
            int tierCount,
            double value,
            double min,
            double max,
            double tierFrom,
            Double nextFrom,
            boolean giftedToday,
            List<Double> ticks,
            String nameKey,
            String titleKey,
            String tierKey) {
        public Entry {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
            name = clip(name, MAX_NAME_CHARS);
            title = clip(title, MAX_TITLE_CHARS);
            tierId = clip(tierId, MAX_TIER_CHARS);
            tierName = clip(tierName, MAX_NAME_CHARS);
            tierCount = Math.max(0, Math.min(MAX_TICKS, tierCount));
            tierIndex = Math.max(-1, Math.min(tierCount - 1, tierIndex));
            value = finite(value);
            min = finite(min);
            max = finite(max);
            tierFrom = finite(tierFrom);
            nextFrom = nextFrom == null || !Double.isFinite(nextFrom) ? null : nextFrom;
            List<Double> copy = new ArrayList<>();
            if (ticks != null) {
                for (Double tick : ticks) {
                    if (tick != null && Double.isFinite(tick) && copy.size() < MAX_TICKS) {
                        copy.add(tick);
                    }
                }
            }
            ticks = List.copyOf(copy);
            nameKey = Localized.clipKey(nameKey, MAX_KEY_CHARS);
            titleKey = Localized.clipKey(titleKey, MAX_KEY_CHARS);
            tierKey = Localized.clipKey(tierKey, MAX_KEY_CHARS);
        }

        public Entry(Kind kind, TbId id, boolean removed, String name, String title, String tierId, String tierName, int tierIndex,
                int tierCount, double value, double min, double max, double tierFrom, Double nextFrom, boolean giftedToday,
                List<Double> ticks) {
            this(kind, id, removed, name, title, tierId, tierName, tierIndex, tierCount, value, min, max, tierFrom, nextFrom, giftedToday,
                    ticks, null, null, null);
        }

        Entry localized(BinaryOperator<String> translator) {
            return nameKey == null && titleKey == null && tierKey == null ? this
                    : new Entry(kind, id, removed, Localized.resolve(translator, nameKey, name), Localized.resolve(translator, titleKey, title),
                            tierId, Localized.resolve(translator, tierKey, tierName), tierIndex, tierCount, value, min, max, tierFrom,
                            nextFrom, giftedToday, ticks);
        }

        public static Entry removed(Kind kind, TbId id) {
            return new Entry(kind, id, true, "", "", "", "", -1, 0, 0, 0, 0, 0, null, false, List.of());
        }

        public double progress() {
            double top = nextFrom == null ? max : nextFrom;
            double span = top - tierFrom;
            if (span <= 0) {
                return 1.0;
            }
            return Math.max(0, Math.min(1, (value - tierFrom) / span));
        }

        public double fraction() {
            double span = max - min;
            return span <= 0 ? 0 : Math.max(0, Math.min(1, (value - min) / span));
        }

        void write(ByteWriter out) {
            out.writeByte(kind.ordinal());
            out.writeId(id);
            out.writeBoolean(removed);
            if (removed) {
                return;
            }
            out.writeString(name, MAX_NAME_CHARS);
            out.writeString(title, MAX_TITLE_CHARS);
            out.writeString(tierId, MAX_TIER_CHARS);
            out.writeString(tierName, MAX_NAME_CHARS);
            out.writeSignedVarInt(tierIndex);
            out.writeUnsignedVarInt(tierCount, MAX_TICKS);
            out.writeDouble(value);
            out.writeDouble(min);
            out.writeDouble(max);
            out.writeDouble(tierFrom);
            out.writeBoolean(nextFrom != null);
            if (nextFrom != null) {
                out.writeDouble(nextFrom);
            }
            out.writeBoolean(giftedToday);
            out.writeUnsignedVarInt(ticks.size(), MAX_TICKS);
            for (Double tick : ticks) {
                out.writeDouble(tick);
            }
            out.writeNullableString(nameKey, MAX_KEY_CHARS);
            out.writeNullableString(titleKey, MAX_KEY_CHARS);
            out.writeNullableString(tierKey, MAX_KEY_CHARS);
        }

        static Entry read(ByteReader in) throws MalformedMessageException {
            int kindIndex = in.readUnsignedByte();
            if (kindIndex >= Kind.values().length) {
                throw new MalformedMessageException("Unknown relationship kind " + kindIndex);
            }
            Kind kind = Kind.values()[kindIndex];
            TbId id = in.readId();
            if (in.readBoolean()) {
                return removed(kind, id);
            }
            String name = in.readString(MAX_NAME_CHARS);
            String title = in.readString(MAX_TITLE_CHARS);
            String tierId = in.readString(MAX_TIER_CHARS);
            String tierName = in.readString(MAX_NAME_CHARS);
            int tierIndex = in.readSignedVarInt();
            int tierCount = in.readUnsignedVarInt(MAX_TICKS);
            double value = in.readFiniteDouble();
            double min = in.readFiniteDouble();
            double max = in.readFiniteDouble();
            double tierFrom = in.readFiniteDouble();
            Double nextFrom = in.readBoolean() ? in.readFiniteDouble() : null;
            boolean gifted = in.readBoolean();
            int tickCount = in.readUnsignedVarInt(MAX_TICKS);
            List<Double> ticks = new ArrayList<>(tickCount);
            for (int i = 0; i < tickCount; i++) {
                ticks.add(in.readFiniteDouble());
            }
            return new Entry(kind, id, false, name, title, tierId, tierName, tierIndex, tierCount, value, min, max, tierFrom, nextFrom, gifted, ticks,
                    in.readNullableString(MAX_KEY_CHARS), in.readNullableString(MAX_KEY_CHARS), in.readNullableString(MAX_KEY_CHARS));
        }
    }

    public record Toast(Kind kind, String name, String tierName, boolean up, String nameKey, String tierKey) {
        public Toast {
            Objects.requireNonNull(kind, "kind");
            name = clip(name, MAX_NAME_CHARS);
            tierName = clip(tierName, MAX_NAME_CHARS);
            nameKey = Localized.clipKey(nameKey, MAX_KEY_CHARS);
            tierKey = Localized.clipKey(tierKey, MAX_KEY_CHARS);
        }

        public Toast(Kind kind, String name, String tierName, boolean up) {
            this(kind, name, tierName, up, null, null);
        }

        Toast localized(BinaryOperator<String> translator) {
            return new Toast(kind, Localized.resolve(translator, nameKey, name), Localized.resolve(translator, tierKey, tierName), up);
        }

        void write(ByteWriter out) {
            out.writeByte(kind.ordinal());
            out.writeString(name, MAX_NAME_CHARS);
            out.writeString(tierName, MAX_NAME_CHARS);
            out.writeBoolean(up);
            out.writeNullableString(nameKey, MAX_KEY_CHARS);
            out.writeNullableString(tierKey, MAX_KEY_CHARS);
        }

        static Toast read(ByteReader in) throws MalformedMessageException {
            int kindIndex = in.readUnsignedByte();
            if (kindIndex >= Kind.values().length) {
                throw new MalformedMessageException("Unknown relationship kind " + kindIndex);
            }
            return new Toast(Kind.values()[kindIndex], in.readString(MAX_NAME_CHARS), in.readString(MAX_NAME_CHARS), in.readBoolean(),
                    in.readNullableString(MAX_KEY_CHARS), in.readNullableString(MAX_KEY_CHARS));
        }
    }

    public RelationshipSync {
        entries = entries == null ? List.of() : List.copyOf(entries);
        toasts = toasts == null ? List.of() : List.copyOf(toasts);
        if (entries.size() > MAX_ENTRIES) {
            throw new IllegalArgumentException("At most " + MAX_ENTRIES + " entries per message");
        }
        if (toasts.size() > MAX_TOASTS) {
            throw new IllegalArgumentException("At most " + MAX_TOASTS + " toasts per message");
        }
    }

    public static List<RelationshipSync> chunks(boolean replaceAll, List<Entry> entries, List<Toast> toasts) {
        List<RelationshipSync> messages = new ArrayList<>();
        List<Toast> firstToasts = toasts == null ? List.of() : toasts.subList(Math.max(0, toasts.size() - MAX_TOASTS), toasts.size());
        List<Entry> all = entries == null ? List.of() : entries;
        int index = 0;
        do {
            int end = Math.min(all.size(), index + MAX_ENTRIES);
            messages.add(new RelationshipSync(replaceAll && index == 0, all.subList(index, end), index == 0 ? firstToasts : List.of()));
            index = end;
        } while (index < all.size());
        return messages;
    }

    public RelationshipSync localized(BinaryOperator<String> translator) {
        return new RelationshipSync(replaceAll, entries.stream().map(entry -> entry.localized(translator)).toList(),
                toasts.stream().map(toast -> toast.localized(translator)).toList());
    }

    public static RelationshipSync read(ByteReader in) throws MalformedMessageException {
        boolean replaceAll = in.readBoolean();
        int count = in.readUnsignedVarInt(MAX_ENTRIES);
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(Entry.read(in));
        }
        int toastCount = in.readUnsignedVarInt(MAX_TOASTS);
        List<Toast> toasts = new ArrayList<>(toastCount);
        for (int i = 0; i < toastCount; i++) {
            toasts.add(Toast.read(in));
        }
        return new RelationshipSync(replaceAll, entries, toasts);
    }

    public void write(ByteWriter out) {
        out.writeBoolean(replaceAll);
        out.writeUnsignedVarInt(entries.size(), MAX_ENTRIES);
        for (Entry entry : entries) {
            entry.write(out);
        }
        out.writeUnsignedVarInt(toasts.size(), MAX_TOASTS);
        for (Toast toast : toasts) {
            toast.write(out);
        }
    }

    private static String clip(String text, int maxChars) {
        return Localized.clip(text, maxChars);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : 0;
    }
}
