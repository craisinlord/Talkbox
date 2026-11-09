package com.craisinlord.talkbox.core.api.camera;

@FunctionalInterface
public interface CameraPreset {
    CameraView frame(CameraShot shot);
}
