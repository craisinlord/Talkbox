package com.craisinlord.talkbox.mc.content;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.core.load.ContentCategories;
import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

public final class TalkboxContentReloader extends SimplePreparableReloadListener<Map<String, Map<TbId, String>>> {
    public static final String LISTENER_ID = "content";
    private static final String EXTENSION = ".json";
    private static final String PREFIX = ContentCategories.ROOT + "/";

    @Override
    protected Map<String, Map<TbId, String>> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return collect(manager);
    }

    @Override
    protected void apply(Map<String, Map<TbId, String>> content, ResourceManager manager, ProfilerFiller profiler) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().contentReloaded(content);
        }
    }

    public static Map<String, Map<TbId, String>> collect(ResourceManager manager) {
        Map<String, Map<TbId, String>> byCategory = new TreeMap<>();
        Map<ResourceLocation, Resource> resources = manager.listResources(ContentCategories.ROOT, location -> location.getPath().endsWith(EXTENSION));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation location = entry.getKey();
            String relative = location.getPath().substring(PREFIX.length(), location.getPath().length() - EXTENSION.length());
            int slash = relative.indexOf('/');
            if (slash <= 0 || slash == relative.length() - 1) {
                Talkbox.LOGGER.warn("Ignoring Talkbox file outside a category folder: {}", location);
                continue;
            }
            String category = relative.substring(0, slash);
            String path = relative.substring(slash + 1);
            if (!TbId.isValidPath(path)) {
                Talkbox.LOGGER.warn("Ignoring Talkbox file with invalid id: {}", location);
                continue;
            }
            try {
                String json = read(entry.getValue());
                byCategory.computeIfAbsent(category, key -> new TreeMap<>()).put(TbId.of(location.getNamespace(), path), json);
            } catch (IOException e) {
                Talkbox.LOGGER.warn("Could not read Talkbox file {}: {}", location, e.getMessage());
            }
        }
        for (String known : ContentCategories.ALL) {
            byCategory.computeIfAbsent(known, key -> new TreeMap<>());
        }
        Map<String, Map<TbId, String>> frozen = new LinkedHashMap<>();
        byCategory.forEach((category, files) -> frozen.put(category, Collections.unmodifiableMap(files)));
        return Collections.unmodifiableMap(frozen);
    }

    public static ResourceLocation listenerId() {
        return McIds.talkbox(LISTENER_ID);
    }

    private static String read(Resource resource) throws IOException {
        try (Reader reader = resource.openAsReader()) {
            StringWriter writer = new StringWriter();
            reader.transferTo(writer);
            return writer.toString();
        }
    }
}
