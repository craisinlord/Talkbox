package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.server.ContentReloader;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

public record PackSource(Kind kind, String pack) implements Comparable<PackSource> {
    private static final Comparator<PackSource> ORDER = Comparator.comparing(PackSource::kind).thenComparing(PackSource::pack);

    public enum Kind {
        OTHER(""), GLOBAL(ContentReloader.GLOBAL_PREFIX), DEV(ContentReloader.DEV_PREFIX), RESOURCES("resources/");

        private final String prefix;

        Kind(String prefix) {
            this.prefix = prefix;
        }

        public String prefix() {
            return prefix;
        }
    }

    public PackSource {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(pack, "pack");
    }

    public static PackSource parse(String name) {
        for (Kind kind : Kind.values()) {
            if (kind != Kind.OTHER && name.startsWith(kind.prefix)) {
                return new PackSource(kind, name.substring(kind.prefix.length()));
            }
        }
        return new PackSource(Kind.OTHER, name);
    }

    public static PackSource global(String pack) {
        return new PackSource(Kind.GLOBAL, pack);
    }

    public String name() {
        return kind.prefix + pack;
    }

    public static boolean isAsset(ContentKey key) {
        return key.category().startsWith("asset:") || EditorPaths.isMedia(key);
    }

    public String refusal(ContentKey key) {
        if (kind == Kind.RESOURCES && !isAsset(key)) {
            return "Resource packs hold no Talkbox data files";
        }
        if ((kind == Kind.GLOBAL || kind == Kind.DEV) && isAsset(key)) {
            return "The game does not load resource files from talkbox/packs. Keep them in a folder in resourcepacks";
        }
        return "";
    }

    public boolean isDatapacks() {
        return kind == Kind.OTHER && pack.equals(ContentReloader.DATAPACK_SOURCE);
    }

    public Optional<Path> folder(Path gameOrNull) {
        if (gameOrNull == null || kind == Kind.OTHER) {
            return Optional.empty();
        }
        return Optional.of(switch (kind) {
            case GLOBAL -> ContentReloader.globalPacksFolder(gameOrNull);
            case DEV -> ContentReloader.devPacksFolder(gameOrNull);
            default -> ContentReloader.resourcePacksFolder(gameOrNull);
        });
    }

    @Override
    public int compareTo(PackSource other) {
        return ORDER.compare(this, other);
    }
}
