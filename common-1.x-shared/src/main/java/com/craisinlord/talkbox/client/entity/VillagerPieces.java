package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.LoggerFactory;

public final class VillagerPieces {
    private static final String FOLDER = "optifine/cem/";
    private static final Set<String> RULE_KEYS = Set.of("models", "professions");
    private static final Map<String, String> PARTS = Map.of("head", "head", "body", "body", "arms", "arms", "right_leg", "right_leg",
            "left_leg", "left_leg");
    private static final Look NONE = new Look(List.of(), false);

    private final Map<TbId, Look> looks = new HashMap<>();
    private Map<String, String> files;

    public void reload() {
        looks.clear();
        files = null;
    }

    public Look of(TbId profession) {
        return looks.computeIfAbsent(profession, this::load);
    }

    private Look load(TbId profession) {
        if (Talkbox.runtime().loader().isModLoaded("entity_model_features")) {
            return NONE;
        }
        String file = files().getOrDefault(profession == null ? "" : profession.toString(), "villager");
        try {
            Optional<Resource> found = resource(FOLDER + file + ".jem");
            return found.isEmpty() ? NONE : read(found.get());
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("Talkbox").warn("Cannot read the villager shape {}{}.jem, its extra pieces are left out", FOLDER, file, e);
            return NONE;
        }
    }

    private Map<String, String> files() {
        if (files == null) {
            files = new HashMap<>();
            try {
                Optional<Resource> found = resource(FOLDER + "villager.properties");
                if (found.isPresent()) {
                    readRules(found.get());
                }
            } catch (IOException | RuntimeException e) {
                LoggerFactory.getLogger("Talkbox").warn("Cannot read {}villager.properties", FOLDER, e);
            }
        }
        return files;
    }

    private void readRules(Resource resource) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = resource.openAsReader()) {
            properties.load(reader);
        }
        Map<Integer, Map<String, String>> rules = new TreeMap<>();
        for (String key : properties.stringPropertyNames()) {
            int dot = key.lastIndexOf('.');
            if (dot > 0 && key.substring(dot + 1).matches("\\d{1,6}")) {
                rules.computeIfAbsent(Integer.parseInt(key.substring(dot + 1)), n -> new HashMap<>())
                        .put(key.substring(0, dot), properties.getProperty(key).trim());
            }
        }
        for (Map<String, String> rule : rules.values()) {
            if (!rule.keySet().equals(RULE_KEYS)) {
                continue;
            }
            String model = rule.get("models").split("\\s+")[0];
            for (String name : rule.get("professions").split("\\s+")) {
                String bare = name.replaceFirst(":[\\d,\\-]+$", "");
                files.putIfAbsent(bare.contains(":") ? bare : "minecraft:" + bare, model.equals("1") ? "villager" : "villager" + model);
            }
        }
    }

    private static Look read(Resource resource) throws IOException {
        JsonObject root;
        try (Reader reader = resource.openAsReader()) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        }
        float[] size = {64f, 64f};
        if (root.has("textureSize")) {
            size[0] = root.getAsJsonArray("textureSize").get(0).getAsFloat();
            size[1] = root.getAsJsonArray("textureSize").get(1).getAsFloat();
        }
        List<Extra> extras = new ArrayList<>();
        boolean brimless = false;
        for (JsonElement element : root.getAsJsonArray("models")) {
            JsonObject part = element.getAsJsonObject();
            String name = part.has("part") ? part.get("part").getAsString() : "";
            if (name.equals("headwear2")) {
                brimless = !part.has("boxes") && PackPiece.children(part).isEmpty();
            }
            if (!PARTS.containsKey(name)) {
                continue;
            }
            for (JsonObject child : PackPiece.children(part)) {
                if (child.has("texture")) {
                    PackPiece holder = PackPiece.holder(part);
                    holder.add(PackPiece.read(child, size));
                    extras.add(new Extra(PARTS.get(name), texture(child.get("texture").getAsString()), holder));
                }
            }
        }
        return new Look(List.copyOf(extras), brimless);
    }

    private static ResourceLocation texture(String text) {
        String path = text.endsWith(".png") ? text : text + ".png";
        if (path.startsWith("./")) {
            path = FOLDER + path.substring(2);
        } else if (path.startsWith("~/")) {
            path = "optifine/" + path.substring(2);
        } else if (!path.contains("/")) {
            path = FOLDER + path;
        }
        ResourceLocation id = ResourceLocation.tryParse(path);
        if (id == null) {
            throw new IllegalArgumentException("Invalid texture '" + text + "'");
        }
        return id;
    }

    private static Optional<Resource> resource(String path) {
        return Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.tryParse(path));
    }

    public record Look(List<Extra> extras, boolean brimless) {}

    public record Extra(String part, ResourceLocation texture, PackPiece piece) {}
}
