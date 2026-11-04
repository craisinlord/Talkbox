package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.authoring.AuthoringLint;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentLoader;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.load.source.CachingContentSource;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.MergedContent;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public record ContentSnapshot(List<ContentSource> sources, MergedContent files, ContentSet content, Map<ContentKey, JsonObject> trees,
        ContentProblems problems, LoadMemo memo) {
    public static ContentSnapshot load(List<? extends ContentSource> sources, ContentLoader loader) {
        return load(sources, loader, AssetFiles.Found.NONE, new LoadMemo());
    }

    public static ContentSnapshot load(List<? extends ContentSource> sources, ContentLoader loader, AssetFiles.Found assets, LoadMemo memo) {
        List<ContentSource> cached = CachingContentSource.wrap(sources);
        Map<ContentKey, JsonObject> trees = new TreeMap<>();
        ContentSet content = loader.load(cached, trees, memo);
        ContentProblems problems = new ContentProblems();
        problems.addAll(content.problems());
        AuthoringLint.applyTrees(trees, assets, problems, memo);
        return new ContentSnapshot(cached, MergedContent.merge(cached, new ContentProblems()), content, trees, problems, memo);
    }

    public Optional<ContentFile> file(ContentKey key) {
        return files.file(key.category(), key.id());
    }
}
