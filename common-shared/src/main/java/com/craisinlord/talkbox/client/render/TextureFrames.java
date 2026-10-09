package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.PanelLayer;
import com.craisinlord.talkbox.core.style.PictureSize;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;

public final class TextureFrames {
    private static final Map<TbId, PictureSize> SIZES = new ConcurrentHashMap<>();

    private TextureFrames() {}

    public static int height(PanelLayer layer) {
        if (!layer.frames()) {
            return layer.textureHeight();
        }
        return SIZES.computeIfAbsent(layer.texture(), TextureFrames::read).heightAt(layer.textureWidth(), layer.textureHeight());
    }

    public static void clear() {
        SIZES.clear();
    }

    private static PictureSize read(TbId texture) {
        Resource resource = Minecraft.getInstance().getResourceManager().getResource(McIds.toMc(texture)).orElse(null);
        if (resource == null) {
            return PictureSize.UNKNOWN;
        }
        try (InputStream in = resource.open()) {
            return PictureSize.readPng(in);
        } catch (IOException e) {
            return PictureSize.UNKNOWN;
        }
    }
}
