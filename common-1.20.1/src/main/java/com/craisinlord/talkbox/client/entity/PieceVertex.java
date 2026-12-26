package com.craisinlord.talkbox.client.entity;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

final class PieceVertex {
    private PieceVertex() {}

    static void put(VertexConsumer consumer, Vector3f at, float u, float v, int overlay, int light, Vector3f normal) {
        consumer.vertex(at.x, at.y, at.z, 1f, 1f, 1f, 1f, u, v, overlay, light, normal.x, normal.y, normal.z);
    }
}
