package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.DirectoryContentSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class EditorPaths {
    public static final String EDITOR_PACK = "editor";
    private static final Set<String> ASSET_FOLDERS = Set.of("speakers", "themes", "cameras", "gestures", "emotes", "models", "styles");
    private static final String EXTENSION = ".json";
    public static final String PICTURES = "media:textures";
    public static final String SOUNDS = "media:sounds";
    public static final String SOUND_EVENTS = "media:events";
    private static final int MAX_SEGMENT = 100;
    private static final Pattern DEVICE = Pattern.compile("(con|prn|aux|nul|conin\\$|conout\\$|com[0-9¹²³]|lpt[0-9¹²³])(\\..*)?");
    private static final Pattern PLAIN = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PACK = Pattern.compile("[^/\\\\:*?\"<>|\\x00-\\x1f]+");

    private EditorPaths() {}

    public static Path resolve(Path packsFolder, String pack, ContentKey key) throws EditorFileException {
        Path file = locate(packsFolder, pack, key);
        checkReal(packsFolder, file);
        return file;
    }

    static Path locate(Path packsFolder, String pack, ContentKey key) throws EditorFileException {
        if (!isPackName(pack)) {
            throw new EditorFileException("The pack folder '" + pack + "' has a name Talkbox does not write to");
        }
        Path folder;
        Path file;
        try {
            folder = packsFolder.resolve(pack);
            file = folder;
            for (String segment : segments(key)) {
                file = file.resolve(segment);
            }
        } catch (InvalidPathException e) {
            throw new EditorFileException("'" + key.id() + "' is not a file name this computer can use");
        }
        if (!folder.normalize().equals(folder) || !file.normalize().equals(file) || !file.startsWith(folder) || !folder.startsWith(packsFolder)) {
            throw new EditorFileException("The file would be outside its pack");
        }
        return file;
    }

    public static String extension(ContentKey key) {
        return switch (key.category()) {
            case PICTURES -> ".png";
            case SOUNDS -> ".ogg";
            default -> EXTENSION;
        };
    }

    public static boolean isMedia(ContentKey key) {
        return key.category().startsWith("media:");
    }

    public static boolean isPackName(String pack) {
        return PACK.matcher(pack).matches() && !isUnsafe(pack);
    }

    static List<String> segments(ContentKey key) throws EditorFileException {
        boolean asset = key.category().startsWith("asset:");
        String folder = asset ? key.category().substring("asset:".length()) : "";
        List<String> segments;
        if (!asset && ContentCategories.ALL.contains(key.category())) {
            segments = new ArrayList<>(List.of("data", key.id().namespace(), DirectoryContentSource.CONTENT_ROOT, key.category()));
        } else if (asset && ASSET_FOLDERS.contains(folder)) {
            segments = new ArrayList<>(List.of("assets", key.id().namespace(), DirectoryContentSource.CONTENT_ROOT, folder));
        } else if (key.category().equals(SOUND_EVENTS)) {
            if (!key.id().path().equals("sounds")) {
                throw new EditorFileException("'" + key.id() + "' is not a file name Talkbox writes to");
            }
            segments = new ArrayList<>(List.of("assets", key.id().namespace()));
        } else if (key.category().equals(PICTURES) || key.category().equals(SOUNDS)) {
            segments = new ArrayList<>(List.of("assets", key.id().namespace(), key.category().equals(PICTURES) ? "textures" : "sounds"));
        } else if (asset && folder.equals("lang")) {
            String locale = key.id().path();
            if (!locale.matches("[a-z]{2,3}_[a-z]{2,4}")) {
                throw new EditorFileException("Use a language name like en_us");
            }
            segments = new ArrayList<>(List.of("assets", key.id().namespace(), "lang"));
        } else {
            throw new EditorFileException("The editor cannot change " + key.category() + " files");
        }
        String[] path = key.id().path().split("/", -1);
        for (int i = 0; i < path.length; i++) {
            segments.add(i == path.length - 1 ? path[i] + extension(key) : path[i]);
        }
        if (path[path.length - 1].isEmpty()) {
            throw new EditorFileException("'" + key.id() + "' is not a file name Talkbox writes to");
        }
        for (String segment : segments) {
            if (!PLAIN.matcher(segment).matches() || isUnsafe(segment)) {
                throw new EditorFileException("'" + key.id() + "' is not a file name Talkbox writes to");
            }
        }
        return segments;
    }

    static boolean isUnsafe(String segment) {
        return segment.isEmpty() || segment.length() > MAX_SEGMENT || segment.startsWith(".") || segment.endsWith(".") || segment.endsWith(" ")
                || DEVICE.matcher(segment.toLowerCase(Locale.ROOT)).matches();
    }

    static void checkReal(Path root, Path file) throws EditorFileException {
        try {
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new EditorFileException("'" + file.getFileName() + "' is not a plain file");
                }
                if (!file.toRealPath().getFileName().toString().equals(file.getFileName().toString())) {
                    throw new EditorFileException("The file's name on disk is spelled differently");
                }
            }
            Path existing = file.getParent();
            while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
                existing = existing.getParent();
            }
            if (existing == null) {
                throw new EditorFileException("The folder does not exist");
            }
            if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
                if (root.startsWith(existing)) {
                    return;
                }
                throw new EditorFileException("The file is not inside its pack");
            }
            Path real = root.toRealPath();
            if (!existing.startsWith(root) || !existing.toRealPath().equals(real.resolve(root.relativize(existing).toString()).normalize())) {
                throw new EditorFileException("The file is behind a link to another folder");
            }
        } catch (IOException e) {
            throw new EditorFileException("The file could not be checked: " + e.getClass().getSimpleName());
        }
    }
}
