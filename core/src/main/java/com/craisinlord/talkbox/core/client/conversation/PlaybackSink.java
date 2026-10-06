package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.client.camera.CameraMove;
import com.craisinlord.talkbox.core.client.camera.CameraTune;

interface PlaybackSink {
    void mood(String mood);

    void music(String value, double fadeSeconds);

    void camera(String preset, CameraTune tune, CameraMove move);

    void cue();
}
