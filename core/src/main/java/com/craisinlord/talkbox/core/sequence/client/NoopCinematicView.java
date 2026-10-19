package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import java.util.Optional;

public final class NoopCinematicView implements CinematicView {
    public static final NoopCinematicView INSTANCE = new NoopCinematicView();

    private NoopCinematicView() {}

    @Override
    public void begin(SequenceStart start) {}

    @Override
    public void present(CinematicFrame frame) {}

    @Override
    public void end(SequenceEnd.Reason reason) {}

    @Override
    public Optional<Vec3> entityPosition(int networkId) {
        return Optional.empty();
    }

    @Override
    public Vec3 playerPosition() {
        return Vec3.ZERO;
    }

    @Override
    public CameraPose currentCamera() {
        return new CameraPose(Vec3.ZERO, 0f, 0f, Float.NaN);
    }
}
