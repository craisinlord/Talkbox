package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongSupplier;

public final class EditorFiles {
    public static final String ABSENT = "absent";
    private static final String TEMP_PREFIX = ".";
    private static final String TEMP_SUFFIX = ".talkbox-tmp";
    private static final String FOLDER_PROBE = "talkbox-probe.json";
    public static final long OWN_WRITE_MILLIS = 30_000L;
    private static final int MAX_OWN_WRITES = 256;
    public static final int MAX_MEDIA_BYTES = 6 * 1024 * 1024;

    public record Target(ContentKey key, String source, Path root, Path file) {
        public Target {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(root, "root");
            Objects.requireNonNull(file, "file");
        }
    }

    public record Content(String text, String revision) {}

    @FunctionalInterface
    public interface Mover {
        void move(Path from, Path to) throws IOException;
    }

    private final EditorHistory history;
    private final int maxBytes;
    private final Mover mover;
    private final LongSupplier clock;
    private final Map<Path, Own> ownWrites = new HashMap<>();
    private final Map<Path, Long> ownFolders = new HashMap<>();
    private final Object writing = new Object();

    private record Own(String revision, long at) {}

    public EditorFiles(EditorHistory history, int maxBytes) {
        this(history, maxBytes, () -> System.nanoTime() / 1_000_000L);
    }

    public EditorFiles(EditorHistory history, int maxBytes, LongSupplier clockMillis) {
        this(history, maxBytes, clockMillis, EditorFiles::replace);
    }

    EditorFiles(EditorHistory history, int maxBytes, Mover mover) {
        this(history, maxBytes, () -> System.nanoTime() / 1_000_000L, mover);
    }

    private EditorFiles(EditorHistory history, int maxBytes, LongSupplier clockMillis, Mover mover) {
        this.history = Objects.requireNonNull(history, "history");
        this.maxBytes = maxBytes;
        this.mover = Objects.requireNonNull(mover, "mover");
        this.clock = Objects.requireNonNull(clockMillis, "clockMillis");
    }

    public static Target target(Path packsFolder, String pack, String source, ContentKey key) throws EditorFileException {
        Path root = packsFolder.toAbsolutePath().normalize();
        return new Target(key, source, root, EditorPaths.resolve(root, pack, key));
    }

    public static Target quickTarget(Path packsFolder, String pack, String source, ContentKey key, Map<Path, String> checkedFolders)
            throws EditorFileException {
        Path root = packsFolder.toAbsolutePath().normalize();
        Path file = EditorPaths.locate(root, pack, key);
        String problem = checkedFolders.computeIfAbsent(file.getParent(), folder -> {
            try {
                EditorPaths.checkReal(root, folder.resolve(FOLDER_PROBE));
                return "";
            } catch (EditorFileException e) {
                return e.getMessage();
            }
        });
        if (!problem.isEmpty()) {
            throw new EditorFileException(problem);
        }
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new EditorFileException("'" + file.getFileName() + "' is not a plain file");
        }
        return new Target(key, source, root, file);
    }

    public void check(String text) throws EditorFileException {
        checked(text);
    }

    private byte[] checked(String text) throws EditorFileException {
        byte[] bytes = encode(text);
        if (bytes.length > maxBytes) {
            throw new EditorFileException("The file would be larger than " + maxBytes + " bytes");
        }
        return bytes;
    }

    public Content read(Target target) throws EditorFileException {
        EditorPaths.checkReal(target.root(), target.file());
        return decode(bytes(target.file(), maxBytes));
    }

    public String revision(Target target) throws EditorFileException {
        EditorPaths.checkReal(target.root(), target.file());
        return Files.exists(target.file(), LinkOption.NOFOLLOW_LINKS) ? revision(bytes(target.file(), limit(target))) : ABSENT;
    }

    public String writeMedia(Target target, byte[] bytes, String expectedRevision, String player, long now) throws EditorFileException {
        if (!EditorPaths.isMedia(target.key()) || target.key().category().equals(EditorPaths.SOUND_EVENTS)) {
            throw new EditorFileException("Only pictures and sounds are written this way");
        }
        if (bytes.length > MAX_MEDIA_BYTES) {
            throw new EditorFileException("The file would be larger than " + MAX_MEDIA_BYTES + " bytes");
        }
        synchronized (writing) {
            return write(target, bytes.clone(), expectedRevision, player, now);
        }
    }

    private int limit(Target target) {
        return EditorPaths.isMedia(target.key()) && !target.key().category().equals(EditorPaths.SOUND_EVENTS) ? Math.max(maxBytes, MAX_MEDIA_BYTES) : maxBytes;
    }

    public String write(Target target, String text, String expectedRevision, String player, long now) throws EditorFileException {
        byte[] bytes = checked(text);
        synchronized (writing) {
            return write(target, bytes, expectedRevision, player, now);
        }
    }

    private String write(Target target, byte[] bytes, String expectedRevision, String player, long now) throws EditorFileException {
        byte[] before = expect(target, expectedRevision);
        if (before != null) {
            keep(target, before, player, now);
        }
        Path temp = null;
        String revision = revision(bytes);
        try {
            folders(target);
            EditorPaths.checkReal(target.root(), target.file());
            temp = target.file().resolveSibling(TEMP_PREFIX + target.file().getFileName() + '.' + UUID.randomUUID() + TEMP_SUFFIX);
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            copyPermissions(target.file(), temp);
            expect(target, expectedRevision);
            remember(target.file(), revision);
            mover.move(temp, target.file());
            temp = null;
        } catch (IOException e) {
            forget(target.file(), revision);
            throw new EditorFileException("The file could not be written: " + message(e));
        } finally {
            discard(temp);
        }
        return revision;
    }

    public void delete(Target target, String expectedRevision, String player, long now) throws EditorFileException {
        synchronized (writing) {
            remove(target, expectedRevision, player, now);
        }
    }

    private void remove(Target target, String expectedRevision, String player, long now) throws EditorFileException {
        byte[] before = expect(target, expectedRevision);
        if (before == null) {
            throw EditorFileException.changed();
        }
        keep(target, before, player, now);
        try {
            remember(target.file(), ABSENT);
            Files.delete(target.file());
        } catch (IOException e) {
            forget(target.file(), ABSENT);
            throw new EditorFileException("The file could not be removed: " + message(e));
        }
    }

    public synchronized boolean isOwnWrite(Path changed) {
        Path path = changed.toAbsolutePath().normalize();
        long now = clock.getAsLong();
        Long made = ownFolders.remove(path);
        if (made != null && now - made <= OWN_WRITE_MILLIS && Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            return true;
        }
        Own own = ownWrites.get(path);
        if (own == null) {
            return false;
        }
        if (now - own.at() > OWN_WRITE_MILLIS) {
            ownWrites.remove(path);
            return false;
        }
        String expected = own.revision();
        String actual;
        try {
            actual = Files.exists(path, LinkOption.NOFOLLOW_LINKS) ? revision(bytes(path, Math.max(maxBytes, MAX_MEDIA_BYTES))) : ABSENT;
        } catch (EditorFileException e) {
            actual = "";
        }
        if (!expected.equals(actual)) {
            ownWrites.remove(path);
            return false;
        }
        return true;
    }

    public synchronized void forgetOwnWrites() {
        ownWrites.clear();
        ownFolders.clear();
    }

    public static String revision(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String revision(String text) throws EditorFileException {
        return revision(encode(text));
    }

    private byte[] expect(Target target, String revision) throws EditorFileException {
        EditorPaths.checkReal(target.root(), target.file());
        boolean exists = Files.exists(target.file(), LinkOption.NOFOLLOW_LINKS);
        if (!exists) {
            if (!ABSENT.equals(revision)) {
                throw EditorFileException.changed();
            }
            return null;
        }
        byte[] bytes = bytes(target.file(), limit(target));
        if (!revision(bytes).equals(revision)) {
            throw EditorFileException.changed();
        }
        return bytes;
    }

    private void keep(Target target, byte[] before, String player, long now) throws EditorFileException {
        try {
            history.keep(target.key(), before, player, now);
        } catch (IOException | UncheckedIOException e) {
            throw new EditorFileException("The old version could not be kept, so nothing was written: " + message(e));
        }
    }

    private void folders(Target target) throws IOException {
        Path folder = target.file().getParent();
        for (Path missing = folder; missing != null && !missing.equals(target.root()) && !Files.exists(missing); missing = missing.getParent()) {
            synchronized (this) {
                ownFolders.put(missing.toAbsolutePath().normalize(), clock.getAsLong());
            }
        }
        Files.createDirectories(folder);
    }

    private synchronized void remember(Path file, String revision) {
        if (ownWrites.size() >= MAX_OWN_WRITES) {
            ownWrites.clear();
        }
        ownWrites.put(file.toAbsolutePath().normalize(), new Own(revision, clock.getAsLong()));
    }

    private synchronized void forget(Path file, String revision) {
        Path path = file.toAbsolutePath().normalize();
        Own own = ownWrites.get(path);
        if (own != null && own.revision().equals(revision)) {
            ownWrites.remove(path);
        }
    }

    private static byte[] bytes(Path file, int limit) throws EditorFileException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            long size = channel.size();
            if (size > limit) {
                throw new EditorFileException("The file is larger than " + limit + " bytes");
            }
            ByteBuffer buffer = ByteBuffer.allocate((int) size + 1);
            while (buffer.hasRemaining() && channel.read(buffer) >= 0) {
                if (buffer.position() > limit) {
                    throw new EditorFileException("The file is larger than " + limit + " bytes");
                }
            }
            return Arrays.copyOf(buffer.array(), buffer.position());
        } catch (IOException e) {
            throw new EditorFileException("The file could not be read: " + message(e));
        }
    }

    private static Content decode(byte[] bytes) throws EditorFileException {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
            return new Content(text, revision(bytes));
        } catch (CharacterCodingException e) {
            throw new EditorFileException("The file is not UTF-8");
        }
    }

    private static byte[] encode(String text) throws EditorFileException {
        try {
            ByteBuffer buffer = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(text));
            byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            return bytes;
        } catch (CharacterCodingException e) {
            throw new EditorFileException("The text has a character that cannot be saved");
        }
    }

    private static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void copyPermissions(Path from, Path to) {
        try {
            PosixFileAttributeView old = Files.getFileAttributeView(from, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            PosixFileAttributeView made = Files.getFileAttributeView(to, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (old != null && made != null && Files.exists(from, LinkOption.NOFOLLOW_LINKS)) {
                made.setPermissions(old.readAttributes().permissions());
            }
        } catch (IOException | RuntimeException e) {
            return;
        }
    }

    private static void discard(Path temp) {
        if (temp != null) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException e) {
                return;
            }
        }
    }

    private static String message(Exception e) {
        return e.getClass().getSimpleName().replace("Exception", "");
    }
}
