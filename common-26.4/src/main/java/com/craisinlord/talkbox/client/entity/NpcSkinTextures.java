package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.present.skin.LegacySkin;
import com.craisinlord.talkbox.core.present.skin.SlimSkin;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

final class NpcSkinTextures {
    private static final String LEGACY_PREFIX = "legacy_skin/";
    private static final String WIDE_PREFIX = "wide_skin/";

    private NpcSkinTextures() {}

    static NpcSkinCache.Skin load(Identifier texture, Resource resource, boolean slimArms) {
        try (InputStream stream = resource.open(); NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            Identifier shown = texture;
            if (LegacySkin.isLegacy(width, height)) {
                shown = register(LEGACY_PREFIX, texture, LegacySkin.toSquare(pixels(image), width), width);
            } else if (!slimArms && SlimSkin.isSlim(width, height, image::getPixel)) {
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
            pixels[i] = image.getPixel(i % width, i / width);
        }
        return pixels;
    }

    private static Identifier register(String prefix, Identifier texture, int[] pixels, int width) {
        Identifier id = Identifier.fromNamespaceAndPath(Talkbox.MOD_ID, prefix + texture.getNamespace() + "/" + texture.getPath());
        int[] snapshot = pixels;
        Minecraft.getInstance().getTextureManager().registerProvider(id, new TextureProvider2d() {
            @Override
            public TextureContents prepareState(net.minecraft.server.packs.resources.ResourceManager manager, Identifier textureId) {
                NativeImage reloaded = new NativeImage(width, width, true);
                for (int i = 0; i < snapshot.length; i++) {
                    reloaded.setPixel(i % width, i / width, snapshot[i]);
                }
                return new TextureContents(reloaded, new TextureMetadataSection(false, false, MipmapStrategy.AUTO, 0.0f));
            }
        });
        return id;
    }
}
