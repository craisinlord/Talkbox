package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.client.camera.CameraBody;
import com.craisinlord.talkbox.core.client.camera.SightLines;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import java.util.Optional;

public interface CinematicView {
    float DEFAULT_FOV = 70f;
    float DEFAULT_ASPECT = 16f / 9f;

    void begin(SequenceStart start);

    void present(CinematicFrame frame);

    void end(SequenceEnd.Reason reason);

    Optional<Vec3> entityPosition(int networkId);

    Vec3 playerPosition();

    CameraPose currentCamera();

    default Optional<CameraBody> entityBody(int networkId) {
        return entityPosition(networkId).map(position -> CameraBody.at(position.add(new Vec3(0, Anchor.EYE_HEIGHT, 0))));
    }

    default CameraBody playerBody() {
        return CameraBody.at(playerPosition().add(new Vec3(0, Anchor.EYE_HEIGHT, 0)));
    }

    default float normalFov() {
        return DEFAULT_FOV;
    }

    default float aspect() {
        return DEFAULT_ASPECT;
    }

    default SightLines sight() {
        return SightLines.OPEN;
    }
}
