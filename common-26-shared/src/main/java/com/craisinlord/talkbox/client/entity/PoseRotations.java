package com.craisinlord.talkbox.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionfc;

public final class PoseRotations {
    private PoseRotations() {}

    public static void rotate(PoseStack pose, Quaternionfc rotation) {
        pose.rotateAround(rotation, 0f, 0f, 0f);
    }
}
