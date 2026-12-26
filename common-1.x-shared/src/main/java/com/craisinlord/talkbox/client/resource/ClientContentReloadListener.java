package com.craisinlord.talkbox.client.resource;

import com.craisinlord.talkbox.client.ClientHooks;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.TextureFrames;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.ThemeRequirements;
import java.io.IOException;
import java.io.Reader;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClientContentReloadListener
        extends SimplePreparableReloadListener<Map<ClientContentCategory, Map<TbId, String>>> {
    public static final String JSON_SUFFIX = ".json";
    private static final Logger LOGGER = LoggerFactory.getLogger("Talkbox");

    private final Supplier<ClientHooks> hooks;

    public ClientContentReloadListener(Supplier<ClientHooks> hooks) {
        this.hooks = hooks;
    }

    @Override
    protected Map<ClientContentCategory, Map<TbId, String>> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ClientContentCategory, Map<TbId, String>> result = new EnumMap<>(ClientContentCategory.class);
        for (ClientContentCategory category : ClientContentCategory.values()) {
            result.put(category, Collections.unmodifiableMap(collect(manager, category)));
        }
        return Collections.unmodifiableMap(result);
    }

    @Override
    protected void apply(Map<ClientContentCategory, Map<TbId, String>> content, ResourceManager manager,
            ProfilerFiller profiler) {
        TextureFrames.clear();
        if (TalkboxClient.ready()) {
            TalkboxClient.state().skins().clearTextures();
            TalkboxClient.state().models().reload();
            TalkboxClient.state().disguises().reloadPieces();
        }
        hooks.get().onClientContentReload(content);
    }

    private static Map<TbId, String> collect(ResourceManager manager, ClientContentCategory category) {
        String directory = category.directory();
        Map<TbId, String> files = new LinkedHashMap<>();
        Map<ResourceLocation, Resource> found = manager.listResources(directory,
                location -> location.getPath().endsWith(JSON_SUFFIX));
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            ResourceLocation location = entry.getKey();
            String path = location.getPath();
            String idPath = path.substring(directory.length() + 1, path.length() - JSON_SUFFIX.length());
            TbId id = TbId.tryParse(location.getNamespace() + ":" + idPath, location.getNamespace());
            if (id == null) {
                LOGGER.warn("Skipping client content with invalid id {}", location);
                continue;
            }
            if (!category.reads(idPath)) {
                continue;
            }
            try (Reader reader = entry.getValue().openAsReader()) {
                String text = readAll(reader);
                if (category != ClientContentCategory.THEMES
                        || ThemeRequirements.met(text, needed -> manager.getResource(McIds.toMc(needed)).isPresent())) {
                    files.put(id, text);
                }
            } catch (IOException e) {
                LOGGER.warn("Failed to read client content {}", location, e);
            }
        }
        return files;
    }

    private static String readAll(Reader reader) throws IOException {
        StringBuilder builder = new StringBuilder();
        char[] buffer = new char[4096];
        int read;
        while ((read = reader.read(buffer)) >= 0) {
            builder.append(buffer, 0, read);
        }
        return builder.toString();
    }
}
