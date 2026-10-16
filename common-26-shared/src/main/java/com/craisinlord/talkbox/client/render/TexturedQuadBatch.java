package com.craisinlord.talkbox.client.render;

import net.minecraft.resources.Identifier;

public final class TexturedQuadBatch {
    private TbGraphics graphics;
    private Identifier texture;
    private int textureWidth;
    private int textureHeight;
    private int color;

    public TexturedQuadBatch begin(TbGraphics graphics, Identifier texture, int textureWidth, int textureHeight,
            int argb) {
        this.graphics = graphics;
        this.texture = texture;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
        this.color = argb;
        return this;
    }

    public void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        quad(x0, y0, x1, y1, u0, v0, u1, v1, false);
    }

    public void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, boolean turned) {
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        if (turned) {
            graphics.turnedTexture(texture, textureWidth, textureHeight, x0, y0, x1, y1, u0, v0, u1, v1, color);
            return;
        }
        graphics.texture(texture, textureWidth, textureHeight, x0, y0, x1, y1, u0, v0, u1, v1, color);
    }

    public void end() {
        graphics = null;
        texture = null;
    }
}
