package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Easing;
import java.util.List;

public final class CameraDirector {
    public static final int SHORT_LINE = 60;
    public static final int LINES_PER_SHOT = 3;
    public static final int CUT_MS = 0;
    public static final int GLIDE_MS = 1400;
    public static final int REPLY_GLIDE_MS = 900;
    public static final int SETTLE_MS = 900;

    public record Shot(TbId preset, CameraTune tune, CameraMove move) {}

    private static final List<TbId> ROTATION = List.of(CameraPresets.OVER_SHOULDER, CameraPresets.TWO_SHOT, CameraPresets.FACE);

    private int lines;
    private int turn;
    private int held;
    private TbId current;
    private TbId beforeReply;

    public void reset() {
        lines = 0;
        turn = 0;
        held = 0;
        current = null;
        beforeReply = null;
    }

    public Shot line(String text) {
        String trimmed = text == null ? "" : text.strip();
        Shot shot;
        if (lines == 0) {
            shot = new Shot(CameraPresets.TWO_SHOT, CameraTune.NONE, move(SETTLE_MS));
        } else if (trimmed.length() <= SHORT_LINE && trimmed.endsWith("!") && !CameraPresets.LOW_ANGLE.equals(current)) {
            shot = new Shot(CameraPresets.LOW_ANGLE, CameraTune.NONE, move(CUT_MS));
        } else if (CameraPresets.REVERSE.equals(current) && beforeReply != null) {
            shot = new Shot(beforeReply, CameraTune.NONE, move(GLIDE_MS));
        } else if (current != null && !CameraPresets.REVERSE.equals(current) && held < LINES_PER_SHOT) {
            shot = new Shot(current, CameraTune.NONE, null);
        } else {
            shot = new Shot(next(), CameraTune.NONE, move(GLIDE_MS));
        }
        lines++;
        held = shot.preset().equals(current) ? held + 1 : 1;
        current = shot.preset();
        return shot;
    }

    public Shot choices() {
        if (!CameraPresets.REVERSE.equals(current)) {
            beforeReply = current;
        }
        current = CameraPresets.REVERSE;
        held = 0;
        return new Shot(CameraPresets.REVERSE, CameraTune.NONE, move(REPLY_GLIDE_MS));
    }

    public Shot handIn() {
        current = CameraPresets.OVER_SHOULDER;
        held = 0;
        return new Shot(CameraPresets.OVER_SHOULDER, CameraTune.NONE, move(SETTLE_MS));
    }

    public static boolean holds(Shot shot) {
        return shot.move() == null;
    }

    private TbId next() {
        TbId preset = ROTATION.get(turn % ROTATION.size());
        turn++;
        if (preset.equals(current)) {
            preset = ROTATION.get(turn % ROTATION.size());
            turn++;
        }
        return preset;
    }

    private static CameraMove move(int durationMs) {
        return new CameraMove(durationMs, durationMs == 0 ? Easing.LINEAR : Easing.SMOOTH);
    }
}
