package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.server.ContentReloader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

public final class EditorSources {
    public static final String FOLDER_PACK_PREFIX = "file/";
    public static final String EDITOR_SOURCE = PackSource.global(EditorPaths.EDITOR_PACK).name();

    public record Access(EditorFiles.Target target, boolean copy, boolean datapack, String problem) {
        public Access {
            problem = problem == null ? "" : problem;
        }

        public boolean writable() {
            return target != null;
        }
    }

    private final Path game;
    private final Path datapacks;
    private final boolean globalPacks;
    private final EditorFiles files;
    private final Function<ContentKey, Optional<String>> winners;

    public EditorSources(Path gameOrNull, Path datapacksOrNull, boolean globalPacks, EditorFiles files,
            Function<ContentKey, Optional<String>> winners) {
        this.game = gameOrNull;
        this.datapacks = datapacksOrNull;
        this.globalPacks = globalPacks;
        this.files = Objects.requireNonNull(files, "files");
        this.winners = Objects.requireNonNull(winners, "winners");
    }

    public Access access(String source, ContentKey key, String text) {
        PackSource pack = PackSource.parse(source);
        if (!pack.refusal(key).isEmpty()) {
            return new Access(null, false, false, pack.refusal(key));
        }
        Optional<Path> packs = pack.folder(game);
        boolean copy = pack.isDatapacks() && !PackSource.isAsset(key);
        String problem = "";
        try {
            if (packs.isPresent()) {
                return own(packs.get(), pack.pack(), source, key, text);
            }
            Optional<EditorFiles.Target> found = copy ? datapack(source, key, text) : Optional.empty();
            if (found.isPresent()) {
                return new Access(found.get(), false, true, null);
            }
        } catch (EditorFileException e) {
            problem = e.getMessage();
            copy = false;
        }
        return copy ? copy(key, problem) : new Access(null, false, false, problem);
    }

    private Access own(Path packs, String pack, String source, ContentKey key, String text) throws EditorFileException {
        EditorFiles.Target target = EditorFiles.target(packs, pack, source, key);
        if (!files.read(target).text().equals(text)) {
            throw new EditorFileException("The file was changed on disk");
        }
        return new Access(target, false, false, null);
    }

    private Access copy(ContentKey key, String problem) {
        if (game == null || !globalPacks) {
            return new Access(null, false, false, problem);
        }
        try {
            EditorFiles.Target target = EditorFiles.target(ContentReloader.globalPacksFolder(game), EditorPaths.EDITOR_PACK, EDITOR_SOURCE, key);
            if (!files.revision(target).equals(EditorFiles.ABSENT)) {
                return new Access(null, false, false, "The editor pack has a copy of this file that is not used");
            }
            return new Access(target, true, false, null);
        } catch (EditorFileException e) {
            return new Access(null, false, false, e.getMessage());
        }
    }

    private static boolean isInOverlay(Path pack, EditorFiles.Target target) throws EditorFileException {
        Path inside = pack.toAbsolutePath().normalize().relativize(target.file());
        try (Stream<Path> children = Files.list(pack)) {
            return children.anyMatch(child -> !child.getFileName().toString().equals("data") && Files.exists(child.resolve(inside)));
        } catch (IOException | UncheckedIOException e) {
            throw new EditorFileException("The pack folder could not be read");
        }
    }

    private Optional<EditorFiles.Target> datapack(String source, ContentKey key, String text) throws EditorFileException {
        if (datapacks == null) {
            return Optional.empty();
        }
        String winner = winners.apply(key).filter(id -> id.startsWith(FOLDER_PACK_PREFIX)).orElse(null);
        if (winner == null) {
            return Optional.empty();
        }
        String folder = winner.substring(FOLDER_PACK_PREFIX.length());
        if (!EditorPaths.isPackName(folder) || !Files.isDirectory(datapacks.resolve(folder).resolve("data"))) {
            return Optional.empty();
        }
        EditorFiles.Target target = EditorFiles.target(datapacks, folder, source, key);
        if (isInOverlay(datapacks.resolve(folder), target)) {
            return Optional.empty();
        }
        if (!Files.exists(target.file()) || !files.read(target).text().equals(text)) {
            throw new EditorFileException("The file was changed on disk; run /reload first");
        }
        return Optional.of(target);
    }
}
