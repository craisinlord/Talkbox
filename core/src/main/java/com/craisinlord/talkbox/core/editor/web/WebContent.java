package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import java.util.List;

final class WebContent {
    record Loaded(String revision, EditorWorkspace.Frame frame, AssetFiles.Found assets, ContentSnapshot snapshot) {}

    private final EditorWorkspace workspace;
    private final LoadMemo memo = new LoadMemo();
    private Loaded loaded;

    WebContent(EditorWorkspace workspace) {
        this.workspace = workspace;
    }

    synchronized void forget() {
        loaded = null;
    }

    synchronized Loaded now() throws WebException {
        String revision = workspace.revision();
        if (loaded == null || !loaded.revision().equals(revision)) {
            EditorWorkspace.Frame frame = workspace.frame();
            AssetFiles.Found assets = AssetFiles.inPacks(frame.assetPacks());
            loaded = new Loaded(revision, frame, assets, snapshot(frame, assets, frame.sources()));
        }
        return loaded;
    }

    synchronized Loaded last() throws WebException {
        return loaded == null ? now() : loaded;
    }

    synchronized ContentSnapshot with(Loaded now, List<WebChange> changes) throws WebException {
        return snapshot(now.frame(), now.assets(), WebChange.in(now.snapshot().sources(), changes));
    }

    private ContentSnapshot snapshot(EditorWorkspace.Frame frame, AssetFiles.Found assets, List<ContentSource> sources) throws WebException {
        ContentSnapshot made = workspace.load(() -> {
            try {
                ContentSnapshot snapshot = ContentSnapshot.load(sources, frame.loader(), assets, memo);
                snapshot.problems().addAll(frame.listing());
                return snapshot;
            } catch (StackOverflowError e) {
                return null;
            }
        });
        if (made == null) {
            throw new WebException(409, "A file is nested too deeply to be read");
        }
        return made;
    }
}
