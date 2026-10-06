package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;

public record QuestWaypointsMessage(List<Waypoint> waypoints) implements ClientboundMessage {
    public static final int MAX_WAYPOINTS = 32;
    public static final int MAX_LABEL_CHARS = 256;
    public static final int MAX_KEY_CHARS = 128;
    private static final String ADDON_OBJECTIVE = "";

    public QuestWaypointsMessage {
        waypoints = List.copyOf(waypoints);
        if (waypoints.size() > MAX_WAYPOINTS) {
            throw new IllegalArgumentException("Too many waypoints: " + waypoints.size());
        }
    }

    public QuestWaypointsMessage localized(BinaryOperator<String> translator) {
        return new QuestWaypointsMessage(waypoints.stream().map(waypoint -> waypoint.localized(translator)).toList());
    }

    public static QuestWaypointsMessage read(ByteReader in) throws MalformedMessageException {
        return new QuestWaypointsMessage(in.readList(MAX_WAYPOINTS, Waypoint::read));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeList(waypoints, MAX_WAYPOINTS, (o, waypoint) -> waypoint.write(o));
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onQuestWaypoints(this);
    }

    public record Waypoint(TbId quest, String objective, String label, TbId dimension, double x, double y, double z, boolean npc,
            NpcHandle handle, Label translated) {
        public Waypoint(TbId quest, String objective, String label, TbId dimension, double x, double y, double z, boolean npc) {
            this(quest, objective, label, dimension, x, y, z, npc, null, null);
        }

        public Waypoint(TbId quest, String objective, String label, TbId dimension, double x, double y, double z, boolean npc,
                NpcHandle handle) {
            this(quest, objective, label, dimension, x, y, z, npc, handle, null);
        }

        public Waypoint {
            Objects.requireNonNull(quest, "quest");
            Objects.requireNonNull(objective, "objective");
            Objects.requireNonNull(label, "label");
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
                throw new IllegalArgumentException("Waypoint coordinates must be finite");
            }
        }

        public static Waypoint addon(TbId id, String label, TbId dimension, double x, double y, double z, boolean npc, NpcHandle handle) {
            return new Waypoint(id, ADDON_OBJECTIVE, label, dimension, x, y, z, npc, handle);
        }

        Waypoint localized(BinaryOperator<String> translator) {
            return translated == null ? this : new Waypoint(quest, objective, QuestDelta.Objective.format(
                    Localized.resolve(translator, translated.key(), label), translated.progress(), translated.required()), dimension, x, y, z,
                    npc, handle);
        }

        public boolean ofQuest() {
            return !objective.equals(ADDON_OBJECTIVE);
        }

        static Waypoint read(ByteReader in) throws MalformedMessageException {
            return new Waypoint(
                    in.readId(),
                    in.readString(MAX_KEY_CHARS),
                    in.readString(MAX_LABEL_CHARS),
                    in.readNullableId(),
                    in.readFiniteDouble(),
                    in.readFiniteDouble(),
                    in.readFiniteDouble(),
                    in.readBoolean(),
                    in.readNullable(BarkPayload::readHandle),
                    in.readNullable(Label::read));
        }

        void write(ByteWriter out) {
            out.writeId(quest);
            out.writeString(objective, MAX_KEY_CHARS);
            out.writeString(label, MAX_LABEL_CHARS);
            out.writeNullableId(dimension);
            out.writeDouble(x);
            out.writeDouble(y);
            out.writeDouble(z);
            out.writeBoolean(npc);
            out.writeNullable(handle, (o, value) -> BarkPayload.writeHandle(value, o));
            out.writeNullable(translated, (o, value) -> value.write(o));
        }
    }

    public record Label(String key, int progress, int required) {
        public Label {
            Objects.requireNonNull(key, "key");
            progress = Math.max(0, Math.min(NetLimits.MAX_OBJECTIVE_AMOUNT, progress));
            required = Math.max(0, Math.min(NetLimits.MAX_OBJECTIVE_AMOUNT, required));
        }

        static Label read(ByteReader in) throws MalformedMessageException {
            return new Label(in.readString(NetLimits.MAX_TRANSLATE_KEY_CHARS), in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT),
                    in.readUnsignedVarInt(NetLimits.MAX_OBJECTIVE_AMOUNT));
        }

        void write(ByteWriter out) {
            out.writeString(key, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeVarInt(progress);
            out.writeVarInt(required);
        }
    }
}
