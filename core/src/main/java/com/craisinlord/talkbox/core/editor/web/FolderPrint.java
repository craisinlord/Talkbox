package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.load.source.DirectoryContentSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class FolderPrint {
    private static final int MAX_VISITS = 50_000;
    private static final int MAX_DEPTH = 64;
    private static final List<String> ROOTS = List.of("data", "assets");

    private long print = 1125899906842597L;
    private int files;
    private int visits;

    private FolderPrint() {}

    public static String ofPacks(List<Path> packs) {
        FolderPrint made = new FolderPrint();
        packs.forEach(made::pack);
        return made.text();
    }

    public static String ofFolders(List<Path> folders) {
        FolderPrint made = new FolderPrint();
        for (Path folder : folders) {
            made.children(folder).forEach(made::pack);
        }
        return made.text();
    }

    private String text() {
        return Long.toHexString(print) + '-' + files;
    }

    private void pack(Path pack) {
        for (String root : ROOTS) {
            for (Path namespace : children(pack.resolve(root))) {
                Path content = namespace.resolve(DirectoryContentSource.CONTENT_ROOT);
                if (Files.isDirectory(content)) {
                    walk(content);
                }
            }
        }
        for (Path namespace : children(pack.resolve("assets"))) {
            Path languages = namespace.resolve("lang");
            if (Files.isDirectory(languages)) walk(languages);
        }
    }

    private List<Path> children(Path folder) {
        if (visits >= MAX_VISITS || !Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(folder)) {
            List<Path> found = children.filter(Files::isDirectory).sorted().limit(MAX_VISITS).toList();
            visits += found.size();
            return found;
        } catch (IOException | UncheckedIOException e) {
            return List.of();
        }
    }

    private void walk(Path root) {
        try {
            mix(root.toString().hashCode());
            Files.walkFileTree(root.toRealPath(), Set.of(), MAX_DEPTH, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return ++visits >= MAX_VISITS ? FileVisitResult.TERMINATE : attrs.isOther() ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() && file.getFileName().toString().endsWith(".json")) {
                        mix(file.toString().hashCode());
                        mix(attrs.size());
                        mix(attrs.lastModifiedTime().toMillis());
                        files++;
                    }
                    return ++visits >= MAX_VISITS ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException failure) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            mix(1);
        }
    }

    private void mix(long value) {
        print = 31 * print + value;
        print ^= print >>> 29;
    }
}
