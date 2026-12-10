package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.authoring.AuthoringLint;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.load.source.CachingContentSource;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.DirectoryContentSource;
import com.craisinlord.talkbox.core.load.source.FileTexts;
import com.craisinlord.talkbox.core.load.source.MemoryContentSource;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class ContentReloader {
    public static final String DATAPACK_SOURCE = "datapacks";
    public static final String GLOBAL_PREFIX = "global/";
    public static final String DEV_PREFIX = "dev/";
    private static final String RESOURCE_PACKS = "resourcepacks";
    public static final String GLOBAL_PACKS = "globalPacks";

    private ContentReloader() {}

    public record Result(ReloadReport report, ServerContent content) {}

    public static Path globalPacksFolder(Path gameDirectory) {
        return gameDirectory.resolve("talkbox").resolve("packs");
    }

    public static Path devPacksFolder(Path gameDirectory) {
        return gameDirectory.resolve("talkbox").resolve("dev");
    }

    public static Path resourcePacksFolder(Path gameDirectory) {
        return gameDirectory.resolve(RESOURCE_PACKS);
    }

    public static List<Path> assetPacks(Path gameDirectory) {
        List<Path> packs = new ArrayList<>();
        if (gameDirectory != null) {
            packs.addAll(AssetFiles.packsIn(globalPacksFolder(gameDirectory)));
            packs.addAll(AssetFiles.packsIn(devPacksFolder(gameDirectory)));
            packs.addAll(AssetFiles.packsIn(gameDirectory.resolve(RESOURCE_PACKS)));
        }
        return packs;
    }

    public static List<ContentSource> sources(Map<String, Map<TbId, String>> jsonByCategory, PackConfig config, Path gameDirectory,
            ContentProblems listing) {
        return sources(jsonByCategory, config, gameDirectory, listing, FileTexts.NONE);
    }

    public static List<ContentSource> sources(Map<String, Map<TbId, String>> jsonByCategory, PackConfig config, Path gameDirectory,
            ContentProblems listing, FileTexts texts) {
        List<ContentSource> sources = new ArrayList<>();
        MemoryContentSource.Builder datapacks = MemoryContentSource.builder(DATAPACK_SOURCE);
        if (jsonByCategory != null) {
            jsonByCategory.forEach((category, files) -> {
                if (category != null && files != null) {
                    files.forEach((id, json) -> {
                        if (id != null && json != null) {
                            datapacks.add(category, id, json);
                        }
                    });
                }
            });
        }
        sources.add(datapacks.build());
        if (gameDirectory != null && config.features().isEnabled(GLOBAL_PACKS)) {
            sources.addAll(DirectoryContentSource.packsIn(GLOBAL_PREFIX, globalPacksFolder(gameDirectory), listing, texts));
        }
        if (gameDirectory != null && config.devMode()) {
            sources.addAll(DirectoryContentSource.packsIn(DEV_PREFIX, devPacksFolder(gameDirectory), listing, texts));
        }
        return CachingContentSource.wrap(sources);
    }

    public static Result load(Map<String, Map<TbId, String>> jsonByCategory, PackConfig config, Path gameDirectory) {
        ContentProblems listing = new ContentProblems();
        try {
            List<ContentSource> sources = sources(jsonByCategory, config, gameDirectory, listing);
            Map<ContentKey, JsonObject> trees = new TreeMap<>();
            LoadMemo memo = TalkboxBootstrap.contentMemo();
            ContentSet set = TalkboxBootstrap.contentLoader(config).load(sources, trees, memo);
            try {
                AuthoringLint.applyTrees(trees, AssetFiles.inPacks(assetPacks(gameDirectory)), set.problems(), memo);
            } catch (RuntimeException e) {
                set.problems().info(null, "", "Flag usage check skipped: " + e.getClass().getSimpleName());
            }
            ContentProblems all = new ContentProblems();
            all.addAll(listing);
            all.addAll(set.problems());
            return new Result(ReloadReport.of(set.size(), all), ServerContent.of(set, config));
        } catch (RuntimeException | LinkageError e) {
            String message = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            return new Result(ReloadReport.failed(message, listing.all()), null);
        }
    }
}
