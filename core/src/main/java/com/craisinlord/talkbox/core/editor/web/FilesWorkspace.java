package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorHistory;
import com.craisinlord.talkbox.core.editor.server.EditorPaths;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.DirectoryContentSource;
import com.craisinlord.talkbox.core.load.source.FileTexts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FilesWorkspace implements EditorWorkspace {
    private static final String DATA = "data";

    private final Path folder;
    private final boolean single;
    private final EditorFiles files;
    private final FileTexts texts = new FileTexts();

    public FilesWorkspace(Path folder) throws IOException {
        this.folder = folder.toRealPath();
        this.single = Files.isDirectory(this.folder.resolve(DATA));
        if (single && this.folder.getParent() == null) {
            throw new IOException("A pack cannot be a whole drive");
        }
        this.files = new EditorFiles(EditorHistory.none(), PackConfig.EditorRules.DEFAULTS.maxFileBytes());
    }

    @Override
    public String mode() {
        return "files";
    }

    @Override
    public String title() {
        return folder.getFileName() == null ? folder.toString() : folder.getFileName().toString();
    }

    @Override
    public String id() {
        return mode() + ' ' + folder;
    }

    @Override
    public Optional<String> history() {
        return Optional.empty();
    }

    @Override
    public String author() {
        return "page";
    }

    private Path packs() {
        return single ? folder.getParent() : folder;
    }

    @Override
    public Frame frame() {
        ContentProblems listing = new ContentProblems();
        List<ContentSource> sources = new ArrayList<>();
        if (single) {
            sources.add(new DirectoryContentSource(title(), folder, texts));
        } else {
            sources.addAll(DirectoryContentSource.packsIn("", folder, listing, texts));
        }
        List<Pack> packs = new ArrayList<>();
        List<Path> assets = new ArrayList<>(single ? List.of(folder) : AssetFiles.packsIn(folder));
        for (ContentSource source : sources) {
            boolean linked = Files.isSymbolicLink(packs().resolve(source.name()));
            packs.add(new Pack(source.name(), source.name(), packs().resolve(source.name()).toString(), Kind.FILES, !linked, !linked,
                    linked ? "The pack folder is a link" : ""));
        }
        return new Frame(sources, TalkboxBootstrap.contentLoader(PackConfig.DEFAULTS), packs, assets, files, this::access, listed(), this::target, listing);
    }

    private EditorSources.Access access(String source, ContentKey key, String text) {
        try {
            EditorFiles.Target target = target(source, key);
            return files.read(target).text().equals(text) ? new EditorSources.Access(target, false, false, "")
                    : new EditorSources.Access(null, false, false, "The file was changed on disk");
        } catch (EditorFileException e) {
            return new EditorSources.Access(null, false, false, e.getMessage());
        }
    }

    private Access listed() {
        Map<Path, String> folders = new HashMap<>();
        return (source, key, text) -> {
            try {
                return new EditorSources.Access(EditorFiles.quickTarget(packs(), source, source, key, folders), false, false, "");
            } catch (EditorFileException e) {
                return new EditorSources.Access(null, false, false, e.getMessage());
            }
        };
    }

    private EditorFiles.Target target(String source, ContentKey key) throws EditorFileException {
        return EditorFiles.target(packs(), source, source, key);
    }

    @Override
    public String revision() {
        return single ? FolderPrint.ofPacks(List.of(folder)) : FolderPrint.ofFolders(List.of(folder));
    }

    @Override
    public Optional<Live> live() {
        return Optional.empty();
    }

    @Override
    public Pack createPack(String name) throws WebException {
        if (single) {
            throw new WebException(409, "The editor was started for one pack; start it for a folder of packs to add one");
        }
        return makePack(folder, name, name, Kind.FILES);
    }

    public static Pack makePack(Path packs, String name, String source, Kind kind) throws WebException {
        if (!EditorPaths.isPackName(name)) {
            throw new WebException(409, "A pack cannot be named " + name + " on this computer");
        }
        Path pack = packs.resolve(name);
        try {
            if (Files.exists(pack, LinkOption.NOFOLLOW_LINKS)) {
                throw new WebException(409, "There is already a folder named " + name);
            }
            Files.createDirectories(pack.resolve(DATA));
        } catch (IOException e) {
            throw new WebException(409, "The folder could not be made: " + e.getClass().getSimpleName());
        }
        return new Pack(source, name, pack.toString(), kind, true, true, "");
    }
}
