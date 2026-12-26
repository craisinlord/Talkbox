package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class DirectoryContentSource implements ContentSource {
    public static final String CONTENT_ROOT = "talkbox";
    private static final String EXTENSION = ".json";

    private final String name;
    private final Path root;
    private final FileTexts texts;

    public DirectoryContentSource(String name, Path root) {
        this(name, root, FileTexts.NONE);
    }

    public DirectoryContentSource(String name, Path root, FileTexts texts) {
        this.name = Objects.requireNonNull(name, "name");
        this.root = Objects.requireNonNull(root, "root");
        this.texts = Objects.requireNonNull(texts, "texts");
    }

    public static List<ContentSource> packsIn(String namePrefix, Path packsFolder, ContentProblems problems) {
        return packsIn(namePrefix, packsFolder, problems, FileTexts.NONE);
    }

    public static List<ContentSource> packsIn(String namePrefix, Path packsFolder, ContentProblems problems, FileTexts texts) {
        if (!Files.isDirectory(packsFolder)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(packsFolder)) {
            return children
                    .filter(child -> Files.isDirectory(child.resolve("data")))
                    .sorted(Comparator.comparing(child -> child.getFileName().toString()))
                    .map(child -> (ContentSource) new DirectoryContentSource(namePrefix + child.getFileName(), child, texts))
                    .collect(Collectors.toList());
        } catch (IOException | UncheckedIOException e) {
            problems.error(null, packsFolder.toString(), "Could not list packs: " + e.getMessage());
            return List.of();
        }
    }

    public Path root() {
        return root;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<ContentFile> files(ContentProblems problems) {
        Path data = root.resolve("data");
        if (!Files.isDirectory(data)) {
            return List.of();
        }
        List<ContentFile> result = new ArrayList<>();
        try (Stream<Path> namespaces = Files.list(data)) {
            for (Path namespaceDir : namespaces.sorted().collect(Collectors.toList())) {
                Path contentDir = namespaceDir.resolve(CONTENT_ROOT);
                if (Files.isDirectory(contentDir)) {
                    collectNamespace(namespaceDir.getFileName().toString(), contentDir, result, problems);
                }
            }
        } catch (IOException | UncheckedIOException e) {
            problems.error(null, name, "Could not read content folder " + data + ": " + e.getMessage());
        }
        return result;
    }

    private void collectNamespace(String namespace, Path contentDir, List<ContentFile> out, ContentProblems problems) throws IOException {
        if (!TbId.isValidNamespace(namespace)) {
            problems.warning(null, relative(contentDir), "Ignored folder: '" + namespace + "' is not a valid namespace (use a-z, 0-9, _ - .)");
            return;
        }
        Map<Path, BasicFileAttributes> jsonFiles = new TreeMap<>();
        Files.walkFileTree(contentDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                if (file.getFileName().toString().endsWith(EXTENSION)
                        && (attributes.isRegularFile() || attributes.isSymbolicLink() && Files.isRegularFile(file))) {
                    jsonFiles.put(file, attributes);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                if (!(e instanceof NoSuchFileException)) {
                    problems.error(null, relative(file), "Could not read: " + e);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path folder, IOException e) {
                if (e != null) {
                    problems.error(null, relative(folder), "Could not list folder: " + e);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        texts.keepOnly(contentDir, jsonFiles.keySet());
        jsonFiles.forEach((file, attributes) -> toContentFile(namespace, contentDir.relativize(file), file, attributes, problems, out));
    }

    private void toContentFile(String namespace, Path relative, Path file, BasicFileAttributes attributes, ContentProblems problems,
            List<ContentFile> out) {
        if (relative.getNameCount() < 2) {
            problems.warning(null, relative(file), "Ignored file: content files must live in a category folder such as talkbox/dialogue/");
            return;
        }
        String category = relative.getName(0).toString();
        String path = relative.subpath(1, relative.getNameCount()).toString().replace('\\', '/');
        path = path.substring(0, path.length() - EXTENSION.length());
        TbId id = TbId.tryParse(path, namespace);
        if (id == null || !id.namespace().equals(namespace)) {
            problems.warning(null, relative(file), "Ignored file: '" + path + "' is not a valid id path (use a-z, 0-9, _ - . /)");
            return;
        }
        out.add(new ContentFile(id, category, name, () -> texts.read(file, attributes)));
    }

    private String relative(Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }
}
