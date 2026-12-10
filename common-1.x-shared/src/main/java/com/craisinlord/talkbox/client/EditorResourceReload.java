package com.craisinlord.talkbox.client;

import com.craisinlord.talkbox.core.editor.web.EditorClientBridge;
import net.minecraft.client.Minecraft;

public final class EditorResourceReload {
    private EditorResourceReload() {}

    public static void install() {
        EditorClientBridge.install(() -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().reloadResourcePacks()));
    }
}
