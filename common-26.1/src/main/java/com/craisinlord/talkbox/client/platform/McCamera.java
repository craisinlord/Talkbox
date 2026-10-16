package com.craisinlord.talkbox.client.platform;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

public final class McCamera {
    private McCamera() {}

    public static Camera main() {
        return Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    public static void refreshVisibleSections() {
        Minecraft.getInstance().levelRenderer.needsUpdate();
    }
}
