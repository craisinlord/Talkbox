package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;

public record QuestDelta(
        TbId questId,
        QuestState state,
        String stageKey,
        String title,
        String journal,
        List<Objective> objectives,
        boolean tracked,
        String category,
        TbId iconItem,
        String titleKey,
        String journalKey,
        boolean initialSync,
        Extra extra) implements ClientboundMessage {
    public QuestDelta(TbId questId, QuestState state, String stageKey, String title, String journal, List<Objective> objectives,
            boolean tracked, String category, TbId iconItem, String titleKey, String journalKey, boolean initialSync) {
        this(questId, state, stageKey, title, journal, objectives, tracked, category, iconItem, titleKey, journalKey, initialSync, Extra.NONE);
    }

    public QuestDelta {
        Objects.requireNonNull(questId, "questId");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(stageKey, "stageKey");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(journal, "journal");
        objectives = List.copyOf(objectives);
        extra = extra == null ? Extra.NONE : extra;
    }

    public QuestDelta(TbId questId, QuestState state, String stageKey, String title, String journal,
            List<Objective> objectives, boolean tracked) {
        this(questId, state, stageKey, title, journal, objectives, tracked, null, null, null, null, false);
    }

    public QuestDelta withInitialSync(boolean value) {
        return new QuestDelta(questId, state, stageKey, title, journal, objectives, tracked, category, iconItem,
                titleKey, journalKey, value, extra);
    }

    public QuestDelta localized(BinaryOperator<String> translator) {
        return new QuestDelta(questId, state, stageKey, Localized.resolve(translator, titleKey, title),
                Localized.resolve(translator, journalKey, journal), objectives.stream().map(objective -> objective.localized(translator)).toList(),
                tracked, Localized.resolve(translator, category, category), iconItem, titleKey, journalKey, initialSync,
                extra.localized(translator));
    }

    public QuestDelta withExtra(Extra value) {
        return new QuestDelta(questId, state, stageKey, title, journal, objectives, tracked, category, iconItem,
                titleKey, journalKey, initialSync, value);
    }

    public static QuestDelta read(ByteReader in) throws MalformedMessageException {
        return new QuestDelta(
                in.readId(),
                in.readEnum(QuestState.class),
                in.readString(NetLimits.MAX_STAGE_KEY_CHARS),
                in.readString(NetLimits.MAX_QUEST_TITLE_CHARS),
                in.readString(NetLimits.MAX_JOURNAL_CHARS),
                in.readList(NetLimits.MAX_OBJECTIVES, Objective::read),
                in.readBoolean(),
                in.readNullableString(NetLimits.MAX_CATEGORY_CHARS),
                in.readNullableId(),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                in.readBoolean(),
                Extra.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeId(questId);
        out.writeEnum(state);
        out.writeString(stageKey, NetLimits.MAX_STAGE_KEY_CHARS);
        out.writeString(title, NetLimits.MAX_QUEST_TITLE_CHARS);
        out.writeString(journal, NetLimits.MAX_JOURNAL_CHARS);
        out.writeList(objectives, NetLimits.MAX_OBJECTIVES, (o, objective) -> objective.write(o));
        out.writeBoolean(tracked);
        out.writeNullableString(category, NetLimits.MAX_CATEGORY_CHARS);
        out.writeNullableId(iconItem);
        out.writeNullableString(titleKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableString(journalKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeBoolean(initialSync);
        extra.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onQuestDelta(this);
    }

    public record Objective(String key, String label, int progress, int required, boolean done, boolean optional, String group,
            boolean bonus, boolean waypoint, String labelKey) {
        public Objective {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(label, "label");
            Checks.range(progress, 0, NetLimits.MAX_OBJECTIVE_AMOUNT, "progress");
            Checks.range(required, 0, NetLimits.MAX_OBJECTIVE_AMOUNT, "required");
            group = group == null || group.isEmpty() ? null : group;
            labelKey = labelKey == null || labelKey.isEmpty() ? null : labelKey;
        }

        public Objective(String key, String label, int progress, int required, boolean done, boolean optional, String group, boolean bonus,
                boolean waypoint) {
            this(key, label, progress, required, done, optional, group, bonus, waypoint, null);
        }

        public Objective(String key, String label, int progress, int required, boolean done, boolean optional) {
            this(key, label, progress, required, done, optional, null, false, false, null);
        }

        public static String format(String label, int progress, int required) {
            return label.replace("{progress}", Integer.toString(progress)).replace("{required}", Integer.toString(required));
        }

        Objective localized(BinaryOperator<String> translator) {
            return labelKey == null ? this : new Objective(key, format(Localized.resolve(translator, labelKey, label), progress, required),
                    progress, required, done, optional, group, bonus, waypoint);
        }

        static Objective read(ByteReader in) throws MalformedMessageException {
            return new Objective(
                    in.readString(NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    in.readString(NetLimits.MAX_OBJECTIVE_LABEL_CHARS),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT),
                    in.readBoolean(),
                    in.readBoolean(),
                    in.readNullableString(NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    in.readBoolean(),
                    in.readBoolean(),
                    in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS));
        }

        void write(ByteWriter out) {
            out.writeString(key, NetLimits.MAX_OBJECTIVE_KEY_CHARS);
            out.writeString(label, NetLimits.MAX_OBJECTIVE_LABEL_CHARS);
            out.writeVarInt(progress);
            out.writeVarInt(required);
            out.writeBoolean(done);
            out.writeBoolean(optional);
            out.writeNullableString(group, NetLimits.MAX_OBJECTIVE_KEY_CHARS);
            out.writeBoolean(bonus);
            out.writeBoolean(waypoint);
            out.writeNullableString(labelKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
    }

    public record Group(String key, String label, int need, int done, String labelKey) {
        public Group {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(label, "label");
            Checks.range(need, 0, NetLimits.MAX_OBJECTIVES, "need");
            Checks.range(done, 0, NetLimits.MAX_OBJECTIVES, "done");
            labelKey = labelKey == null || labelKey.isEmpty() ? null : labelKey;
        }

        public Group(String key, String label, int need, int done) {
            this(key, label, need, done, null);
        }

        Group localized(BinaryOperator<String> translator) {
            return labelKey == null ? this : new Group(key, Localized.resolve(translator, labelKey, label), need, done);
        }

        public boolean satisfied() {
            return done >= need;
        }

        static Group read(ByteReader in) throws MalformedMessageException {
            return new Group(
                    in.readString(NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    in.readString(NetLimits.MAX_OBJECTIVE_LABEL_CHARS),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVES),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVES),
                    in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS));
        }

        void write(ByteWriter out) {
            out.writeString(key, NetLimits.MAX_OBJECTIVE_KEY_CHARS);
            out.writeString(label, NetLimits.MAX_OBJECTIVE_LABEL_CHARS);
            out.writeVarInt(need);
            out.writeVarInt(done);
            out.writeNullableString(labelKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
    }

    public record Extra(long timerMillis, String failReason, boolean abandonable, String repeat, int timesCompleted, int repeatLimit,
            long cooldownMillis, List<Group> groups) {
        public static final Extra NONE = new Extra(-1, null, false, null, 0, 0, 0, List.of());

        public Extra {
            timerMillis = Math.max(-1, timerMillis);
            cooldownMillis = Math.max(0, cooldownMillis);
            failReason = failReason == null || failReason.isEmpty() ? null : failReason;
            repeat = repeat == null || repeat.isEmpty() ? null : repeat;
            Checks.range(timesCompleted, 0, NetLimits.MAX_OBJECTIVE_AMOUNT, "timesCompleted");
            Checks.range(repeatLimit, 0, NetLimits.MAX_OBJECTIVE_AMOUNT, "repeatLimit");
            groups = groups == null ? List.of() : List.copyOf(groups);
        }

        Extra localized(BinaryOperator<String> translator) {
            return groups.isEmpty() ? this : new Extra(timerMillis, failReason, abandonable, repeat, timesCompleted, repeatLimit, cooldownMillis,
                    groups.stream().map(group -> group.localized(translator)).toList());
        }

        public boolean hasTimer() {
            return timerMillis >= 0;
        }

        static Extra read(ByteReader in) throws MalformedMessageException {
            return new Extra(
                    in.readSignedVarLong(),
                    in.readNullableString(NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    in.readBoolean(),
                    in.readNullableString(NetLimits.MAX_OBJECTIVE_KEY_CHARS),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT),
                    in.readVarLong(),
                    in.readList(NetLimits.MAX_OBJECTIVES, Group::read));
        }

        void write(ByteWriter out) {
            out.writeSignedVarLong(timerMillis);
            out.writeNullableString(failReason, NetLimits.MAX_OBJECTIVE_KEY_CHARS);
            out.writeBoolean(abandonable);
            out.writeNullableString(repeat, NetLimits.MAX_OBJECTIVE_KEY_CHARS);
            out.writeVarInt(timesCompleted);
            out.writeVarInt(repeatLimit);
            out.writeVarLong(cooldownMillis);
            out.writeList(groups, NetLimits.MAX_OBJECTIVES, (o, group) -> group.write(o));
        }
    }
}
