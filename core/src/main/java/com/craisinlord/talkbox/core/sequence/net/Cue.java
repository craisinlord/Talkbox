package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraSide;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.sequence.Easing;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.CameraPath;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.LineDisplay;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;

public record Cue(int atMs, Body body) {
    public static final float MAX_ROLL = 180f;
    private static final float MAX_DEGREES = 100_000f;
    private static final float MAX_ORBIT_HEIGHT = 4_096f;
    private static final int CAMERA_KEY = 0;
    private static final int CAMERA_RELEASE = 1;
    private static final int FADE = 2;
    private static final int FLASH = 3;
    private static final int SHAKE = 4;
    private static final int TITLE = 5;
    private static final int LETTERBOX = 6;
    private static final int LINE = 7;
    private static final int CAMERA_ORBIT = 8;

    public Cue {
        if (atMs < 0 || atMs > SequenceNetLimits.MAX_TIME_MS) {
            throw new IllegalArgumentException("atMs " + atMs);
        }
        Objects.requireNonNull(body, "body");
    }

    public Cue localized(BinaryOperator<String> translator) {
        if (body instanceof Title title) {
            return new Cue(atMs, new Title(ValueTags.localize(translator, title.titleKey(), title.title(), title.values()),
                    ValueTags.localize(translator, title.subtitleKey(), title.subtitle(), title.values()), title.fadeInMs(), title.holdMs(),
                    title.fadeOutMs()));
        }
        if (body instanceof Line line) {
            return new Cue(atMs, new Line(line.speaker(), ValueTags.localize(translator, line.translateKey(), line.markup(), line.values()),
                    null, line.display(), line.durationMs(), line.inputBarrier()));
        }
        return this;
    }

    public int endMs() {
        return atMs + body.durationMs();
    }

    public sealed interface Body {
        default int durationMs() {
            return 0;
        }
    }

    public record Shot(TbId preset, WireAnchor of, WireAnchor with, CameraTune tune) {
        public Shot {
            Objects.requireNonNull(preset, "preset");
            Objects.requireNonNull(of, "of");
            Objects.requireNonNull(with, "with");
            tune = tune.level();
        }

        static Shot read(ByteReader in) throws MalformedMessageException {
            TbId preset = in.readId();
            WireAnchor of = WireAnchor.read(in);
            WireAnchor with = WireAnchor.read(in);
            CameraSide side = in.readNullable(reader -> reader.readEnum(CameraSide.class));
            return new Shot(preset, of, with, new CameraTune(side, in.readFiniteDouble(), in.readFiniteDouble(), in.readFiniteDouble(), 0f));
        }

        void write(ByteWriter out) {
            out.writeId(preset);
            of.write(out);
            with.write(out);
            out.writeNullable(tune.side(), ByteWriter::writeEnum);
            out.writeDouble(tune.zoom());
            out.writeDouble(tune.distance());
            out.writeDouble(tune.height());
        }
    }

    public record CameraKey(WireAnchor position, Shot shot, WireAnchor lookAt, Float yaw, Float pitch, Float fov, Float roll, int durationMs,
            Easing easing, CameraPath path) implements Body {
        public CameraKey(WireAnchor position, WireAnchor lookAt, Float yaw, Float pitch, Float fov, int durationMs, Easing easing, CameraPath path) {
            this(position, null, lookAt, yaw, pitch, fov, null, durationMs, easing, path);
        }

        public CameraKey {
            if ((position == null) == (shot == null)) {
                throw new IllegalArgumentException("A camera key needs a position or a shot");
            }
            roll = roll == null ? null : Math.max(-MAX_ROLL, Math.min(MAX_ROLL, roll));
            easing = easing == null ? Easing.EASE_IN_OUT : easing;
            path = path == null ? CameraPath.SPLINE : path;
            durationMs = duration(durationMs);
            if (yaw != null || pitch != null) {
                yaw = yaw == null ? 0f : within(yaw, MAX_DEGREES);
                pitch = pitch == null ? 0f : Math.max(-90f, Math.min(90f, pitch));
            }
            fov = fov == null ? null : Math.max(1f, Math.min(SequenceNetLimits.MAX_FOV, fov));
        }

        public boolean hasAngles() {
            return yaw != null;
        }
    }

    public record CameraOrbit(WireAnchor center, Vec3 axisX, Vec3 axisZ, float fromDegrees, float toDegrees, float fromHeight, float toHeight,
            WireAnchor lookAt, Float fov, int durationMs, Easing easing) implements Body {
        public CameraOrbit {
            Objects.requireNonNull(center, "center");
            Objects.requireNonNull(axisX, "axisX");
            Objects.requireNonNull(axisZ, "axisZ");
            easing = easing == null ? Easing.EASE_IN_OUT : easing;
            durationMs = duration(durationMs);
            fromDegrees = within(fromDegrees, MAX_DEGREES);
            toDegrees = within(toDegrees, MAX_DEGREES);
            fromHeight = within(fromHeight, MAX_ORBIT_HEIGHT);
            toHeight = within(toHeight, MAX_ORBIT_HEIGHT);
            fov = fov == null ? null : Math.max(1f, Math.min(SequenceNetLimits.MAX_FOV, fov));
        }

        public Vec3 offsetAt(double progress) {
            double angle = Math.toRadians(fromDegrees + (toDegrees - fromDegrees) * progress);
            double height = fromHeight + (toHeight - fromHeight) * progress;
            return axisX.scale(Math.sin(angle)).add(axisZ.scale(-Math.cos(angle))).add(new Vec3(0, height, 0));
        }
    }

    public record CameraRelease() implements Body {}

    public record Fade(int color, Float from, float to, int durationMs, Easing easing) implements Body {
        public Fade {
            from = from == null ? null : unit(from);
            to = unit(to);
            durationMs = duration(durationMs);
            easing = easing == null ? Easing.LINEAR : easing;
        }
    }

    public record Flash(int color, int durationMs) implements Body {
        public Flash {
            durationMs = duration(durationMs);
        }
    }

    public record Shake(float amplitude, int durationMs) implements Body {
        public Shake {
            amplitude = Math.max(0f, Math.min(SequenceNetLimits.MAX_SHAKE, amplitude));
            durationMs = duration(durationMs);
        }
    }

    public record Title(String title, String subtitle, int fadeInMs, int holdMs, int fadeOutMs, String titleKey, String subtitleKey,
            List<TextValue> values) implements Body {
        public Title {
            title = SequenceNetLimits.clip(title, SequenceNetLimits.MAX_TITLE_CHARS);
            subtitle = SequenceNetLimits.clip(subtitle, SequenceNetLimits.MAX_TITLE_CHARS);
            fadeInMs = duration(fadeInMs);
            holdMs = duration(holdMs);
            fadeOutMs = duration(fadeOutMs);
            titleKey = Localized.clipKey(titleKey, SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            subtitleKey = Localized.clipKey(subtitleKey, SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            values = TextValues.checked(values);
        }

        public Title(String title, String subtitle, int fadeInMs, int holdMs, int fadeOutMs) {
            this(title, subtitle, fadeInMs, holdMs, fadeOutMs, null, null, List.of());
        }

        public int durationMs() {
            return fadeInMs + holdMs + fadeOutMs;
        }
    }

    public record Letterbox(boolean enabled, float size, int durationMs) implements Body {
        public Letterbox {
            size = Math.max(0f, Math.min(0.5f, size));
            durationMs = duration(durationMs);
        }
    }

    public record Line(TbId speaker, String markup, String translateKey, LineDisplay display, int durationMs, int inputBarrier,
            List<TextValue> values) implements Body {
        public Line {
            Objects.requireNonNull(speaker, "speaker");
            markup = SequenceNetLimits.clip(markup, SequenceNetLimits.MAX_LINE_CHARS);
            translateKey = translateKey == null ? null : SequenceNetLimits.clip(translateKey, SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            display = display == null ? LineDisplay.SUBTITLE : display;
            durationMs = duration(durationMs);
            inputBarrier = Math.max(-1, Math.min(SequenceNetLimits.MAX_BARRIERS, inputBarrier));
            values = TextValues.checked(values);
        }

        public Line(TbId speaker, String markup, String translateKey, LineDisplay display, int durationMs, int inputBarrier) {
            this(speaker, markup, translateKey, display, durationMs, inputBarrier, List.of());
        }

        public boolean waitsForInput() {
            return inputBarrier >= 0;
        }
    }

    private static int duration(int ms) {
        return Math.max(0, Math.min(SequenceNetLimits.MAX_DURATION_MS, ms));
    }

    private static float within(float value, float max) {
        return Math.max(-max, Math.min(max, value));
    }

    private static float unit(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }

    public static Cue read(ByteReader in) throws MalformedMessageException {
        int at = in.readUnsignedVarInt(SequenceNetLimits.MAX_TIME_MS);
        int type = in.readUnsignedByte();
        Body body;
        switch (type) {
            case CAMERA_KEY: {
                int flags = in.readUnsignedByte();
                Shot shot = (flags & 8) != 0 ? Shot.read(in) : null;
                WireAnchor position = shot == null ? WireAnchor.read(in) : null;
                WireAnchor look = (flags & 1) != 0 ? WireAnchor.read(in) : null;
                Float yaw = null;
                Float pitch = null;
                if ((flags & 2) != 0) {
                    yaw = SequencePayload.readRange(in, -MAX_DEGREES, MAX_DEGREES);
                    pitch = SequencePayload.readRange(in, -90f, 90f);
                }
                Float fov = (flags & 4) != 0 ? SequencePayload.readRange(in, 1f, SequenceNetLimits.MAX_FOV) : null;
                Float roll = (flags & 16) != 0 ? SequencePayload.readRange(in, -MAX_ROLL, MAX_ROLL) : null;
                body = new CameraKey(position, shot, look, yaw, pitch, fov, roll, readDuration(in), in.readEnum(Easing.class),
                        in.readEnum(CameraPath.class));
                break;
            }
            case CAMERA_RELEASE:
                body = new CameraRelease();
                break;
            case CAMERA_ORBIT: {
                WireAnchor center = WireAnchor.read(in);
                Vec3 axisX = readVec(in);
                Vec3 axisZ = readVec(in);
                float from = SequencePayload.readRange(in, -MAX_DEGREES, MAX_DEGREES);
                float to = SequencePayload.readRange(in, -MAX_DEGREES, MAX_DEGREES);
                float fromHeight = SequencePayload.readRange(in, -MAX_ORBIT_HEIGHT, MAX_ORBIT_HEIGHT);
                float toHeight = SequencePayload.readRange(in, -MAX_ORBIT_HEIGHT, MAX_ORBIT_HEIGHT);
                WireAnchor look = in.readBoolean() ? WireAnchor.read(in) : null;
                Float fov = in.readBoolean() ? SequencePayload.readRange(in, 1f, SequenceNetLimits.MAX_FOV) : null;
                body = new CameraOrbit(center, axisX, axisZ, from, to, fromHeight, toHeight, look, fov, readDuration(in), in.readEnum(Easing.class));
                break;
            }
            case FADE: {
                int color = in.readInt();
                Float from = in.readBoolean() ? SequencePayload.readUnit(in) : null;
                body = new Fade(color, from, SequencePayload.readUnit(in), readDuration(in), in.readEnum(Easing.class));
                break;
            }
            case FLASH:
                body = new Flash(in.readInt(), readDuration(in));
                break;
            case SHAKE:
                body = new Shake(SequencePayload.readRange(in, 0f, SequenceNetLimits.MAX_SHAKE), readDuration(in));
                break;
            case TITLE:
                body = new Title(in.readString(SequenceNetLimits.MAX_TITLE_CHARS), in.readString(SequenceNetLimits.MAX_TITLE_CHARS),
                        readDuration(in), readDuration(in), readDuration(in), in.readNullableString(SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS),
                        in.readNullableString(SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS), TextValues.read(in));
                break;
            case LETTERBOX:
                body = new Letterbox(in.readBoolean(), SequencePayload.readRange(in, 0f, 0.5f), readDuration(in));
                break;
            case LINE:
                body = new Line(in.readId(), in.readString(SequenceNetLimits.MAX_LINE_CHARS),
                        in.readNullableString(SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS), in.readEnum(LineDisplay.class), readDuration(in),
                        in.readUnsignedVarInt(SequenceNetLimits.MAX_BARRIERS + 1) - 1, TextValues.read(in));
                break;
            default:
                throw new MalformedMessageException("Unknown cue type " + type);
        }
        return new Cue(at, body);
    }

    private static Vec3 readVec(ByteReader in) throws MalformedMessageException {
        return new Vec3(SequencePayload.readCoordinate(in), SequencePayload.readCoordinate(in), SequencePayload.readCoordinate(in));
    }

    private static void writeVec(ByteWriter out, Vec3 value) {
        out.writeDouble(value.x());
        out.writeDouble(value.y());
        out.writeDouble(value.z());
    }

    private static int readDuration(ByteReader in) throws MalformedMessageException {
        return in.readUnsignedVarInt(SequenceNetLimits.MAX_DURATION_MS);
    }

    public void write(ByteWriter out) {
        out.writeVarInt(atMs);
        if (body instanceof CameraKey key) {
            out.writeByte(CAMERA_KEY);
            out.writeByte((key.lookAt() != null ? 1 : 0) | (key.hasAngles() ? 2 : 0) | (key.fov() != null ? 4 : 0)
                    | (key.shot() != null ? 8 : 0) | (key.roll() != null ? 16 : 0));
            if (key.shot() != null) {
                key.shot().write(out);
            } else {
                key.position().write(out);
            }
            if (key.lookAt() != null) {
                key.lookAt().write(out);
            }
            if (key.hasAngles()) {
                out.writeFloat(key.yaw());
                out.writeFloat(key.pitch());
            }
            if (key.fov() != null) {
                out.writeFloat(key.fov());
            }
            if (key.roll() != null) {
                out.writeFloat(key.roll());
            }
            out.writeVarInt(key.durationMs());
            out.writeEnum(key.easing());
            out.writeEnum(key.path());
        } else if (body instanceof CameraOrbit orbit) {
            out.writeByte(CAMERA_ORBIT);
            orbit.center().write(out);
            writeVec(out, orbit.axisX());
            writeVec(out, orbit.axisZ());
            out.writeFloat(orbit.fromDegrees());
            out.writeFloat(orbit.toDegrees());
            out.writeFloat(orbit.fromHeight());
            out.writeFloat(orbit.toHeight());
            out.writeBoolean(orbit.lookAt() != null);
            if (orbit.lookAt() != null) {
                orbit.lookAt().write(out);
            }
            out.writeBoolean(orbit.fov() != null);
            if (orbit.fov() != null) {
                out.writeFloat(orbit.fov());
            }
            out.writeVarInt(orbit.durationMs());
            out.writeEnum(orbit.easing());
        } else if (body instanceof CameraRelease) {
            out.writeByte(CAMERA_RELEASE);
        } else if (body instanceof Fade fade) {
            out.writeByte(FADE);
            out.writeInt(fade.color());
            out.writeBoolean(fade.from() != null);
            if (fade.from() != null) {
                out.writeFloat(fade.from());
            }
            out.writeFloat(fade.to());
            out.writeVarInt(fade.durationMs());
            out.writeEnum(fade.easing());
        } else if (body instanceof Flash flash) {
            out.writeByte(FLASH);
            out.writeInt(flash.color());
            out.writeVarInt(flash.durationMs());
        } else if (body instanceof Shake shake) {
            out.writeByte(SHAKE);
            out.writeFloat(shake.amplitude());
            out.writeVarInt(shake.durationMs());
        } else if (body instanceof Title title) {
            out.writeByte(TITLE);
            out.writeString(title.title(), SequenceNetLimits.MAX_TITLE_CHARS);
            out.writeString(title.subtitle(), SequenceNetLimits.MAX_TITLE_CHARS);
            out.writeVarInt(title.fadeInMs());
            out.writeVarInt(title.holdMs());
            out.writeVarInt(title.fadeOutMs());
            out.writeNullableString(title.titleKey(), SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeNullableString(title.subtitleKey(), SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            TextValues.write(out, title.values());
        } else if (body instanceof Letterbox letterbox) {
            out.writeByte(LETTERBOX);
            out.writeBoolean(letterbox.enabled());
            out.writeFloat(letterbox.size());
            out.writeVarInt(letterbox.durationMs());
        } else if (body instanceof Line line) {
            out.writeByte(LINE);
            out.writeId(line.speaker());
            out.writeString(line.markup(), SequenceNetLimits.MAX_LINE_CHARS);
            out.writeNullableString(line.translateKey(), SequenceNetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeEnum(line.display());
            out.writeVarInt(line.durationMs());
            out.writeVarInt(line.inputBarrier() + 1);
            TextValues.write(out, line.values());
        }
    }
}
