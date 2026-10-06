package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.authoring.AuthoringExports;
import com.craisinlord.talkbox.core.authoring.AuthoringPack;
import com.craisinlord.talkbox.core.authoring.AuthoringTools;
import com.craisinlord.talkbox.core.authoring.ModelFiles;
import com.craisinlord.talkbox.core.authoring.PackAssets;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class AuthoringAccess {
    private final TalkboxServer server;

    AuthoringAccess(TalkboxServer server) {
        this.server = server;
    }

    AssetFiles.Found visibleAssets() {
        List<Path> packs = new ArrayList<>();
        folders().forEach(folder -> packs.addAll(AssetFiles.packsIn(folder)));
        return AssetFiles.inPacks(packs);
    }

    AuthoringTools tools() {
        Path game = server.platform().gameDirectory();
        List<ContentSource> sources = ContentReloader.sources(server.datapackJson(), server.config(), game, new ContentProblems());
        AuthoringPack pack = AuthoringPack.withAssets(server.content().content(), AuthoringPack.rawJson(sources), visibleAssets())
                .withModelFiles(modelFiles()).withLangAssets(langAssets());
        Path exports = AuthoringExports.folder(game == null ? Path.of(".") : game);
        return new AuthoringTools(pack, new AuthoringExports(exports, LocalDateTime::now));
    }

    private List<Path> folders() {
        List<Path> folders = new ArrayList<>();
        Path game = server.platform().gameDirectory();
        if (game != null) {
            folders.add(ContentReloader.globalPacksFolder(game));
            folders.add(ContentReloader.devPacksFolder(game));
            folders.add(game.resolve("resourcepacks"));
        }
        Path datapacks = server.platform().worldDatapacksFolder();
        if (datapacks != null) {
            folders.add(datapacks);
        }
        return folders;
    }

    private PackAssets langAssets() {
        PackAssets assets = PackAssets.empty();
        folders().forEach(assets::addPacksFolder);
        return assets;
    }

    private Map<TbId, ModelFiles.Model> modelFiles() {
        Map<TbId, ModelFiles.Model> models = new TreeMap<>();
        folders().forEach(folder -> models.putAll(ModelFiles.inPacksFolder(folder)));
        return models.isEmpty() ? null : models;
    }
}
