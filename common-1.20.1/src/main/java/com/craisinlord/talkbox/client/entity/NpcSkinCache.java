package com.craisinlord.talkbox.client.entity;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

public final class NpcSkinCache {
    public static final String TEXTURE_SUFFIX = ".png";
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final String MODEL_METADATA = "model";
    private static final String SLIM_MODEL = "slim";
    private static final Skin WIDE_DEFAULT = new Skin(new ResourceLocation("textures/entity/player/wide/steve.png"), false);
    private static final Skin SLIM_DEFAULT = new Skin(new ResourceLocation("textures/entity/player/slim/steve.png"), true);

    private final Map<String, Entry> byName = new ConcurrentHashMap<>();
    private final Map<String, Skin> wideTextures = new ConcurrentHashMap<>();
    private final Map<String, Skin> slimTextures = new ConcurrentHashMap<>();
    private int generation;

    public Skin resolve(String skin, boolean slimArms) {
        if (skin == null || skin.isEmpty()) {
            return defaultSkin(slimArms);
        }
        if (skin.endsWith(TEXTURE_SUFFIX) && skin.indexOf(':') > 0) {
            Map<String, Skin> textures = slimArms ? slimTextures : wideTextures;
            Skin found = textures.get(skin);
            return found != null ? found : textures.computeIfAbsent(skin, key -> loadTexture(key, slimArms));
        }
        Entry entry = byName.get(skin);
        if (entry == null) {
            if (!PLAYER_NAME.matcher(skin).matches()) {
                return defaultSkin(slimArms);
            }
            entry = byName.computeIfAbsent(skin, this::startLookup);
        }
        Skin loaded = entry.skin;
        return loaded == null ? defaultSkin(slimArms) : loaded;
    }

    public void clearTextures() {
        wideTextures.clear();
        slimTextures.clear();
    }

    public void clear() {
        generation++;
        byName.clear();
        wideTextures.clear();
        slimTextures.clear();
    }

    private Entry startLookup(String name) {
        Entry entry = new Entry();
        int started = generation;
        Minecraft minecraft = Minecraft.getInstance();
        SkullBlockEntity.updateGameprofile(new GameProfile(null, name),
                profile -> minecraft.execute(() -> load(minecraft, profile, entry, started)));
        return entry;
    }

    private void load(Minecraft minecraft, GameProfile profile, Entry entry, int started) {
        if (started != generation || profile == null) {
            return;
        }
        minecraft.getSkinManager().registerSkins(profile, (type, location, texture) -> {
            if (type == MinecraftProfileTexture.Type.SKIN && started == generation) {
                entry.skin = new Skin(location, SLIM_MODEL.equals(texture.getMetadata(MODEL_METADATA)));
            }
        }, true);
    }

    public static Skin defaultSkin(boolean slimArms) {
        return slimArms ? SLIM_DEFAULT : WIDE_DEFAULT;
    }

    private static Skin loadTexture(String value, boolean slimArms) {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null) {
            return defaultSkin(slimArms);
        }
        return Minecraft.getInstance().getResourceManager().getResource(id)
                .map(resource -> NpcSkinTextures.load(id, resource, slimArms))
                .orElseGet(() -> defaultSkin(slimArms));
    }

    public record Skin(ResourceLocation texture, boolean slim) {}

    private static final class Entry {
        private volatile Skin skin;
    }
}
