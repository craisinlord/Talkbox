package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Vec3;

@FunctionalInterface
public interface SightLines {
    SightLines OPEN = (from, to) -> 1.0;

    double clearFraction(Vec3 from, Vec3 to);
}
