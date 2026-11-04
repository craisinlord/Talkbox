package com.craisinlord.talkbox.core.authoring.watch;

import com.craisinlord.talkbox.core.api.TbId;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ChangeClassifier {
    public static final String DATA = "data";
    public static final String CONTENT_ROOT = "talkbox";
    private static final String EXTENSION = ".json";
    private static final List<String> TEMP_SUFFIXES = List.of("~", ".tmp", ".temp", ".swp", ".swx", ".swo", ".bak", ".orig", ".crdownload",
            "___jb_tmp___", "___jb_old___");

    private ChangeClassifier() {}

    public static Optional<ContentChange> classify(FileChange change, List<WatchedRoot> roots) {
        Path path = change.path();
        if (path == null) {
            return Optional.empty();
        }
        if (change.type() == FileChange.Type.OVERFLOW) {
            return roots.stream().filter(root -> root.folder().equals(path)).findFirst().map(root -> ContentChange.structural(root, null));
        }
        for (WatchedRoot root : roots) {
            if (path.startsWith(root.folder()) && !path.equals(root.folder())) {
                return classify(change, root, root.folder().relativize(path));
            }
        }
        return Optional.empty();
    }

    private static Optional<ContentChange> classify(FileChange change, WatchedRoot root, Path relative) {
        int count = relative.getNameCount();
        String name = relative.getFileName().toString();
        if (isIgnoredName(name)) {
            return Optional.empty();
        }
        boolean notAFolderChange = name.indexOf('.') > 0 || change.type() == FileChange.Type.MODIFIED;
        if (count == 1) {
            return notAFolderChange ? Optional.empty() : Optional.of(ContentChange.structural(root, change.path()));
        }
        if (!segment(relative, 1).equals(DATA)) {
            return Optional.empty();
        }
        if (count <= 3) {
            return notAFolderChange ? Optional.empty() : Optional.of(ContentChange.structural(root, change.path()));
        }
        if (!segment(relative, 3).equals(CONTENT_ROOT)) {
            return Optional.empty();
        }
        if (count <= 5) {
            return notAFolderChange ? Optional.empty() : Optional.of(ContentChange.structural(root, change.path()));
        }
        if (!name.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            return notAFolderChange ? Optional.empty() : Optional.of(ContentChange.structural(root, change.path()));
        }
        String namespace = segment(relative, 2);
        String category = segment(relative, 4);
        String idPath = relative.subpath(5, count).toString().replace('\\', '/');
        idPath = idPath.substring(0, idPath.length() - EXTENSION.length());
        if (!TbId.isValidNamespace(namespace) || !TbId.isValidPath(idPath)) {
            return Optional.empty();
        }
        return Optional.of(ContentChange.file(root, segment(relative, 0), category, TbId.of(namespace, idPath), change.path(),
                change.type() == FileChange.Type.DELETED));
    }

    public static boolean isIgnoredName(String name) {
        if (name.isEmpty() || name.startsWith(".") || name.startsWith("~") || name.startsWith("#")) {
            return true;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String suffix : TEMP_SUFFIXES) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldWatchDirectory(WatchedRoot root, Path directory) {
        Path normalized = directory.toAbsolutePath().normalize();
        if (normalized.equals(root.folder())) {
            return true;
        }
        if (!normalized.startsWith(root.folder())) {
            return false;
        }
        Path relative = root.folder().relativize(normalized);
        int count = relative.getNameCount();
        if (count == 1) {
            return !isIgnoredName(relative.getFileName().toString());
        }
        if (!segment(relative, 1).equals(DATA)) {
            return false;
        }
        if (count <= 3) {
            return true;
        }
        return segment(relative, 3).equals(CONTENT_ROOT);
    }

    private static String segment(Path relative, int index) {
        return relative.getName(index).toString();
    }
}
