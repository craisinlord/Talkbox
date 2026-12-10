package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentLoader;
import com.craisinlord.talkbox.core.load.source.CachingContentSource;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public interface EditorWorkspace {
    enum Kind {
        GLOBAL, DEV, DATAPACK, FILES, READONLY, RESOURCES
    }

    record Pack(String source, String name, String folder, Kind kind, boolean writable, boolean create, String note) {
        public Pack {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(kind, "kind");
            note = note == null ? "" : note;
        }
    }

    record Live(boolean connected, String player) {}

    record Reload(boolean ok, String message, int kept, int refreshed, int ended) {}

    record Reply(boolean ok, String message) {}

    record Spot(double x, double y, double z, String dimension, int[] block) {}

    record Written(EditorFiles.Target target, String copiedFrom, String original, boolean datapack, String after, String revisionBefore, String revision) {}

    @FunctionalInterface
    interface Access {
        EditorSources.Access access(String source, ContentKey key, String text);
    }

    @FunctionalInterface
    interface Creator {
        EditorFiles.Target create(String source, ContentKey key) throws EditorFileException;
    }

    record Frame(List<ContentSource> sources, ContentLoader loader, List<Pack> packs, List<Path> assetPacks, EditorFiles files, Access access,
            Access listed, Creator creator, ContentProblems listing) {
        public Frame {
            sources = CachingContentSource.wrap(sources);
            packs = List.copyOf(packs);
            assetPacks = List.copyOf(assetPacks);
        }

        Optional<Pack> pack(String source) {
            return packs.stream().filter(pack -> pack.source().equals(source)).findFirst();
        }
    }

    String mode();

    String title();

    String id();

    Optional<String> history();

    String author();

    Frame frame() throws WebException;

    String revision();

    Optional<Live> live() throws WebException;

    default <T> T load(Supplier<T> work) throws WebException {
        return work.get();
    }

    default Optional<Reload> written(List<Written> files) throws WebException {
        return Optional.empty();
    }

    Pack createPack(String name) throws WebException;

    default Reply play(TbId dialogue, String node) throws WebException {
        throw noGame();
    }

    default Reply summon(TbId npc) throws WebException {
        throw noGame();
    }

    default Reply talk(TbId npc) throws WebException {
        throw noGame();
    }

    default Reply sequence(TbId sequence, String track, int step) throws WebException {
        throw noGame();
    }

    default Reply animate(boolean gesture, String name) throws WebException {
        throw noGame();
    }

    default Spot here() throws WebException {
        throw noGame();
    }

    private static WebException noGame() {
        return new WebException(409, "The game is not connected");
    }
}
