package com.craisinlord.talkbox.client.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PackPiece {
    private static final float PIXEL = 1f / 16f;
    private static final int MAX_DEPTH = 32;

    private final Vector3f offset;
    private final Quaternionf rotation;
    private final List<Quad> quads = new ArrayList<>();
    private final List<PackPiece> children = new ArrayList<>();

    private PackPiece(Vector3f offset, Quaternionf rotation) {
        this.offset = offset;
        this.rotation = rotation;
    }

    static PackPiece holder(JsonObject part) {
        Axes axes = Axes.of(part);
        return new PackPiece(axes.point(floats(part, "translate", 3)), new Quaternionf());
    }

    static PackPiece read(JsonObject json, float[] textureSize) {
        return read(json, textureSize, 0);
    }

    private static PackPiece read(JsonObject json, float[] textureSize, int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("pieces nest deeper than " + MAX_DEPTH);
        }
        Axes axes = Axes.of(json);
        Vector3f turn = axes.point(floats(json, "rotate", 3)).mul((float) (Math.PI / 180.0));
        PackPiece piece = new PackPiece(axes.point(floats(json, "translate", 3)), new Quaternionf().rotationZYX(turn.z, turn.y, turn.x));
        float[] size = json.has("textureSize") ? floats(json, "textureSize", 2) : textureSize;
        boolean mirror = json.has("mirrorTexture") && json.get("mirrorTexture").getAsString().contains("u");
        for (JsonElement box : list(json, "boxes")) {
            piece.addBox(box.getAsJsonObject(), axes, size, mirror);
        }
        for (JsonObject child : children(json)) {
            piece.children.add(read(child, size, depth + 1));
        }
        return piece;
    }

    static List<JsonObject> children(JsonObject json) {
        List<JsonObject> found = new ArrayList<>();
        if (json.has("submodel")) {
            found.add(json.getAsJsonObject("submodel"));
        }
        for (JsonElement child : list(json, "submodels")) {
            found.add(child.getAsJsonObject());
        }
        return found;
    }

    void add(PackPiece child) {
        children.add(child);
    }

    void render(PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        pose.pushPose();
        pose.translate(offset.x * PIXEL, offset.y * PIXEL, offset.z * PIXEL);
        pose.mulPose(rotation);
        PoseStack.Pose last = pose.last();
        Vector3f point = new Vector3f();
        Vector3f normal = new Vector3f();
        for (Quad quad : quads) {
            last.normal().transform(quad.normal, normal).normalize();
            for (Corner corner : quad.corners) {
                last.pose().transformPosition(corner.x * PIXEL, corner.y * PIXEL, corner.z * PIXEL, point);
                PieceVertex.put(consumer, point, corner.u, corner.v, overlay, light, normal);
            }
        }
        for (PackPiece child : children) {
            child.render(pose, consumer, light, overlay);
        }
        pose.popPose();
    }

    private void addBox(JsonObject box, Axes axes, float[] size, boolean mirror) {
        float[] at = floats(box, "coordinates", 6);
        float grow = box.has("sizeAdd") ? box.get("sizeAdd").getAsFloat() : 0f;
        float x0 = (axes.x ? -at[0] - at[3] : at[0]) - grow;
        float y0 = (axes.y ? -at[1] - at[4] : at[1]) - grow;
        float z0 = (axes.z ? -at[2] - at[5] : at[2]) - grow;
        float x1 = x0 + at[3] + 2 * grow;
        float y1 = y0 + at[4] + 2 * grow;
        float z1 = z0 + at[5] + 2 * grow;
        if (mirror) {
            float swap = x0;
            x0 = x1;
            x1 = swap;
        }
        Faces uv = Faces.of(box, at[3], at[4], at[5]);
        face(uv.top, size, mirror, new Vector3f(0, -1, 0), x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0);
        face(uv.bottom, size, mirror, new Vector3f(0, 1, 0), x1, y1, z0, x0, y1, z0, x0, y1, z1, x1, y1, z1);
        face(uv.low, size, mirror, new Vector3f(-1, 0, 0), x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(uv.north, size, mirror, new Vector3f(0, 0, -1), x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(uv.high, size, mirror, new Vector3f(1, 0, 0), x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(uv.south, size, mirror, new Vector3f(0, 0, 1), x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
    }

    private void face(float[] uv, float[] size, boolean mirror, Vector3f normal, float... p) {
        if (uv == null || uv[0] == uv[2] || uv[1] == uv[3]) {
            return;
        }
        float u0 = uv[0] / size[0];
        float v0 = uv[1] / size[1];
        float u1 = uv[2] / size[0];
        float v1 = uv[3] / size[1];
        Corner a = new Corner(p[0], p[1], p[2], u1, v0);
        Corner b = new Corner(p[3], p[4], p[5], u0, v0);
        Corner c = new Corner(p[6], p[7], p[8], u0, v1);
        Corner d = new Corner(p[9], p[10], p[11], u1, v1);
        if (mirror) {
            normal.x = -normal.x;
        }
        quads.add(new Quad(mirror ? List.of(d, c, b, a) : List.of(a, b, c, d), normal));
    }

    private static JsonArray list(JsonObject json, String key) {
        return json.has(key) ? json.getAsJsonArray(key) : new JsonArray();
    }

    private static float[] floats(JsonObject json, String key, int count) {
        float[] values = new float[count];
        if (json.has(key)) {
            JsonArray array = json.getAsJsonArray(key);
            for (int i = 0; i < count; i++) {
                values[i] = array.get(i).getAsFloat();
            }
        }
        return values;
    }

    private record Quad(List<Corner> corners, Vector3f normal) {}

    private record Corner(float x, float y, float z, float u, float v) {}

    private record Axes(boolean x, boolean y, boolean z) {
        static Axes of(JsonObject json) {
            String inverted = json.has("invertAxis") ? json.get("invertAxis").getAsString() : "";
            return new Axes(inverted.contains("x"), inverted.contains("y"), inverted.contains("z"));
        }

        Vector3f point(float[] at) {
            return new Vector3f(x ? -at[0] : at[0], y ? -at[1] : at[1], z ? -at[2] : at[2]);
        }
    }

    private record Faces(float[] top, float[] bottom, float[] low, float[] north, float[] high, float[] south) {
        static Faces of(JsonObject box, float w, float h, float d) {
            if (!box.has("textureOffset")) {
                return new Faces(turned(uv(box, "uvUp")), turned(uv(box, "uvDown")), uv(box, "uvEast"), uv(box, "uvNorth"),
                        uv(box, "uvWest"), uv(box, "uvSouth"));
            }
            float[] at = floats(box, "textureOffset", 2);
            float u = at[0];
            float v = at[1];
            float side = v + d;
            float foot = v + d + h;
            return new Faces(new float[] {u + d, v, u + d + w, side}, new float[] {u + d + w, side, u + d + 2 * w, v},
                    new float[] {u, side, u + d, foot}, new float[] {u + d, side, u + d + w, foot},
                    new float[] {u + d + w, side, u + 2 * d + w, foot}, new float[] {u + 2 * d + w, side, u + 2 * d + 2 * w, foot});
        }

        private static float[] uv(JsonObject box, String key) {
            return box.has(key) ? floats(box, key, 4) : null;
        }

        private static float[] turned(float[] uv) {
            return uv == null ? null : new float[] {uv[2], uv[3], uv[0], uv[1]};
        }
    }
}
