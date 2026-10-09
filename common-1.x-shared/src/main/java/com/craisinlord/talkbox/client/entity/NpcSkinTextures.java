package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.present.skin.LegacySkin;
import com.craisinlord.talkbox.core.present.skin.SlimSkin;
import com.craisinlord.talkbox.mc.McIds;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

final class NpcSkinTextures {
    private static final String LEGACY_PREFIX = "legacy_skin/";
    private static final String WIDE_PREFIX = "wide_skin/";

    private NpcSkinTextures() {}

    static NpcSkinCache.Skin load(ResourceLocation texture, Resource resource, boolean slimArms) {
        try (InputStream stream = resource.open(); NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            ResourceLocation shown = texture;
            if (LegacySkin.isLegacy(width, height)) {
                shown = register(LEGACY_PREFIX, texture, LegacySkin.toSquare(pixels(image), width), width);
            } else if (!slimArms && SlimSkin.isSlim(width, height, image::getPixelRGBA)) {
                shown = register(WIDE_PREFIX, texture, SlimSkin.toWide(pixels(image), width), width);
            }
            return new NpcSkinCache.Skin(shown, slimArms);
        } catch (IOException | RuntimeException e) {
            Talkbox.runtime().log().warn("Could not read the NPC skin " + texture + ": " + e.getMessage());
            return new NpcSkinCache.Skin(texture, slimArms);
        }
    }

    private static int[] pixels(NativeImage image) {
        int width = image.getWidth();
        int[] pixels = new int[width * image.getHeight()];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = image.getPixelRGBA(i % width, i / width);
        }
        return pixels;
    }

    private static ResourceLocation register(String prefix, ResourceLocation texture, int[] pixels, int width) {
        NativeImage image = new NativeImage(width, width, true);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixelRGBA(i % width, i / width, pixels[i]);
        }
        ResourceLocation id = McIds.talkbox(prefix + texture.getNamespace() + "/" + texture.getPath());
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return id;
    }
}
