package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.editor.json.JsonEdit;
import com.craisinlord.talkbox.core.editor.json.JsonEditException;
import com.craisinlord.talkbox.core.editor.json.JsonPath;
import com.craisinlord.talkbox.core.editor.json.JsonSplicer;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorPaths;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class WebMedia {
    static final int MAX_PICTURE_BYTES = 2 * 1024 * 1024;
    static final int MAX_SOUND_BYTES = EditorFiles.MAX_MEDIA_BYTES;
    private static final int MAX_LISTED = 4000;
    private static final int MAX_SIDE = 8192;
    private static final double STREAM_SECONDS = 12;
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    record Picture(int width, int height) {}

    record Sound(int channels, int rate, double seconds) {}

    private record Known(long size, long modified, String revision, JsonObject info) {}

    private record Kind(String name, String category, String folder, String extension, int maxBytes) {}

    private static final Kind PICTURES = new Kind("png", EditorPaths.PICTURES, "textures", ".png", MAX_PICTURE_BYTES);
    private static final Kind SOUNDS = new Kind("ogg", EditorPaths.SOUNDS, "sounds", ".ogg", MAX_SOUND_BYTES);

    private final EditorWorkspace workspace;
    private final Map<Path, Known> known = new HashMap<>();

    WebMedia(EditorWorkspace workspace) {
        this.workspace = workspace;
    }

    JsonObject list(WebContent.Loaded now) {
        JsonObject json = new JsonObject();
        JsonArray packs = new JsonArray();
        JsonArray files = new JsonArray();
        Map<Path, Known> seen = new HashMap<>();
        int count = 0;
        boolean cut = false;
        for (Path root : now.frame().assetPacks()) {
            String source = WebListing.assetSource(now.frame(), root);
            boolean writable = writable(now.frame(), source).isPresent();
            if (writable) {
                JsonObject pack = new JsonObject();
                pack.addProperty("source", source);
                pack.addProperty("name", now.frame().pack(source).map(EditorWorkspace.Pack::name).orElse(source));
                pack.add("namespaces", namespaces(root));
                packs.add(pack);
            }
            Path assets = root.resolve("assets");
            if (!Files.isDirectory(assets, LinkOption.NOFOLLOW_LINKS)) continue;
            List<Path> spaces;
            try (Stream<Path> list = Files.list(assets)) {
                spaces = list.filter(path -> Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
            } catch (IOException e) {
                continue;
            }
            for (Path space : spaces) {
                String namespace = space.getFileName().toString();
                if (!NAMESPACE.matcher(namespace).matches()) continue;
                Map<String, Boolean> events = events(space.resolve("sounds.json"));
                for (Kind kind : List.of(PICTURES, SOUNDS)) {
                    Path folder = space.resolve(kind.folder());
                    if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) continue;
                    List<Path> found;
                    try (Stream<Path> walk = Files.walk(folder, 12)) {
                        found = walk.filter(path -> path.getFileName().toString().endsWith(kind.extension()))
                                .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)).sorted().limit(MAX_LISTED + 1L).toList();
                    } catch (IOException | RuntimeException e) {
                        continue;
                    }
                    for (Path file : found) {
                        String relative = folder.relativize(file).toString().replace('\\', '/');
                        String path = relative.substring(0, relative.length() - kind.extension().length());
                        TbId id = TbId.tryParse(namespace + ':' + path, TbId.DEFAULT_NAMESPACE);
                        if (id == null || !id.path().equals(path)) continue;
                        if (++count > MAX_LISTED) {
                            cut = true;
                            break;
                        }
                        files.add(entry(source, kind, id, file, writable, events.containsKey(id.path()), seen));
                    }
                }
            }
        }
        synchronized (known) {
            known.clear();
            known.putAll(seen);
        }
        json.add("packs", packs);
        json.add("files", files);
        json.addProperty("cut", cut);
        return json;
    }

    private JsonObject entry(String source, Kind kind, TbId id, Path file, boolean writable, boolean event, Map<Path, Known> seen) {
        JsonObject json = new JsonObject();
        json.addProperty("source", source);
        json.addProperty("kind", kind.name());
        json.addProperty("id", id.toString());
        json.addProperty("path", id.namespace() + '/' + kind.folder() + '/' + id.path() + kind.extension());
        json.addProperty("writable", writable);
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            json.addProperty("size", attributes.size());
            Known before;
            synchronized (known) {
                before = known.get(file);
            }
            long modified = attributes.lastModifiedTime().toMillis();
            Known now = before != null && before.size() == attributes.size() && before.modified() == modified ? before : null;
            if (now == null && attributes.size() <= kind.maxBytes() * 2L) {
                byte[] bytes = Files.readAllBytes(file);
                now = new Known(attributes.size(), modified, EditorFiles.revision(bytes), describe(kind, bytes));
            }
            if (now != null) {
                seen.put(file, now);
                json.addProperty("revision", now.revision());
                now.info().entrySet().forEach(each -> json.add(each.getKey(), each.getValue()));
            }
        } catch (IOException | RuntimeException e) {
            json.addProperty("size", 0);
        }
        if (kind == SOUNDS) json.addProperty("event", event);
        return json;
    }

    private static JsonObject describe(Kind kind, byte[] bytes) {
        JsonObject json = new JsonObject();
        try {
            if (kind == PICTURES) {
                Picture picture = picture(bytes, false);
                json.addProperty("width", picture.width());
                json.addProperty("height", picture.height());
            } else {
                Sound sound = sound(bytes);
                json.addProperty("channels", sound.channels());
                json.addProperty("seconds", Math.round(sound.seconds() * 10) / 10.0);
            }
        } catch (WebException e) {
            json.addProperty("problem", e.getMessage());
        }
        return json;
    }

    private static JsonArray namespaces(Path root) {
        JsonArray names = new JsonArray();
        try (Stream<Path> list = Files.list(root.resolve("assets"))) {
            list.filter(path -> Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)).map(path -> path.getFileName().toString())
                    .filter(name -> NAMESPACE.matcher(name).matches() && !name.equals("minecraft")).sorted().forEach(names::add);
        } catch (IOException | RuntimeException e) {
            return names;
        }
        return names;
    }

    private static Map<String, Boolean> events(Path file) {
        Map<String, Boolean> events = new HashMap<>();
        try {
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && Files.size(file) < 4 * 1024 * 1024) {
                JsonElement json = JsonParser.parseString(Files.readString(file));
                if (json.isJsonObject()) json.getAsJsonObject().keySet().forEach(name -> events.put(name, true));
            }
        } catch (IOException | RuntimeException e) {
            return events;
        }
        return events;
    }

    private static Optional<EditorWorkspace.Pack> writable(EditorWorkspace.Frame frame, String source) {
        return frame.pack(source).filter(pack -> pack.writable() && pack.create()
                && (pack.kind() == EditorWorkspace.Kind.RESOURCES || pack.kind() == EditorWorkspace.Kind.FILES));
    }

    JsonObject change(WebContent.Loaded now, WebBody body) throws WebException {
        String source = body.text("source");
        Kind kind = switch (body.text("kind")) {
            case "png" -> PICTURES;
            case "ogg" -> SOUNDS;
            default -> throw WebBody.strange();
        };
        TbId id = body.id("id");
        if (!id.path().matches("[a-z0-9_./-]+") || id.path().startsWith("/") || id.path().endsWith("/") || id.path().contains("//")) {
            throw new WebException(400, "Use a to z, 0 to 9, _, -, . and / in the name");
        }
        String base = body.textOrNull("base") == null ? EditorFiles.ABSENT : body.text("base");
        String data = body.textOrNull("data");
        boolean event = kind == SOUNDS && body.flag("event");
        if (writable(now.frame(), source).isEmpty()) {
            throw new WebException(409, "Pictures and sounds can only be added to resource pack folders");
        }
        byte[] bytes = null;
        List<String> notes = new ArrayList<>();
        Sound sound = null;
        if (data != null) {
            try {
                bytes = Base64.getDecoder().decode(data);
            } catch (IllegalArgumentException e) {
                throw WebBody.strange();
            }
            if (bytes.length > kind.maxBytes()) {
                throw new WebException(413, "That file is larger than " + kind.maxBytes() / (1024 * 1024) + " MB");
            }
            if (kind == PICTURES) {
                Picture picture = picture(bytes, true);
                if (id.path().startsWith("entity/") && !(picture.width() == 64 && (picture.height() == 64 || picture.height() == 32))
                        && !(picture.width() == picture.height() && picture.width() % 64 == 0)) {
                    notes.add("Player skins are 64×64. This picture is " + picture.width() + "×" + picture.height() + ", which suits a model texture");
                }
            } else {
                sound = sound(bytes);
                if (sound.channels() > 1) notes.add("Stereo sounds do not fade with distance. Use mono for voices and sounds in the world");
            }
        }
        ContentKey key = new ContentKey(kind.category(), id);
        EditorWorkspace.Frame frame = now.frame();
        EditorFiles files = frame.files();
        List<EditorWorkspace.Written> written = new ArrayList<>();
        long time = System.currentTimeMillis();
        String revision;
        try {
            EditorFiles.Target target = frame.creator().create(source, key);
            String before = files.revision(target);
            if (!before.equals(base)) {
                throw new WebException(409, before.equals(EditorFiles.ABSENT) ? "That file is gone. Open the list again"
                        : base.equals(EditorFiles.ABSENT) ? "There is already a file with that name. Pick Replace on it, or use another name"
                        : "The file was changed on disk. Open the list again");
            }
            Optional<EditorWorkspace.Written> events = Optional.empty();
            if (kind == SOUNDS && (event || bytes == null)) {
                events = soundEvents(frame, source, id, bytes == null ? null : sound, time);
            }
            if (bytes == null) {
                if (before.equals(EditorFiles.ABSENT)) throw new WebException(409, "That file is gone. Open the list again");
                files.delete(target, before, workspace.author(), time);
                prune(target.file());
                revision = EditorFiles.ABSENT;
            } else {
                revision = files.writeMedia(target, bytes, before, workspace.author(), time);
            }
            written.add(new EditorWorkspace.Written(target, null, null, false, "", before, revision));
            events.ifPresent(written::add);
        } catch (EditorFileException e) {
            throw new WebException(409, e.getMessage());
        }
        JsonObject json = new JsonObject();
        json.addProperty("status", "saved");
        json.addProperty("revision", revision);
        JsonArray noted = new JsonArray();
        notes.forEach(noted::add);
        json.add("notes", noted);
        json.add("reload", reload(written));
        return json;
    }

    private Optional<EditorWorkspace.Written> soundEvents(EditorWorkspace.Frame frame, String source, TbId id, Sound sound, long time)
            throws EditorFileException, WebException {
        EditorFiles files = frame.files();
        EditorFiles.Target target = frame.creator().create(source, new ContentKey(EditorPaths.SOUND_EVENTS, new TbId(id.namespace(), "sounds")));
        String before = files.revision(target);
        String name = id.path();
        String text;
        if (before.equals(EditorFiles.ABSENT)) {
            if (sound == null) return Optional.empty();
            JsonObject events = new JsonObject();
            events.add(name, event(id, sound));
            text = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(events) + "\n";
        } else {
            String old = files.read(target).text();
            JsonObject events;
            try {
                JsonElement parsed = JsonParser.parseString(old);
                if (!parsed.isJsonObject()) throw new WebException(409, "sounds.json in that pack is not a JSON object; fix it first");
                events = parsed.getAsJsonObject();
            } catch (RuntimeException e) {
                throw new WebException(409, "sounds.json in that pack is not valid JSON; fix it first");
            }
            Optional<JsonEdit> edit = soundEdit(events, id, sound);
            if (edit.isEmpty()) return Optional.empty();
            if (sound == null && events.size() == 1) {
                files.delete(target, before, workspace.author(), time);
                return Optional.of(new EditorWorkspace.Written(target, null, null, false, "", before, EditorFiles.ABSENT));
            }
            try {
                text = JsonSplicer.apply(old, List.of(edit.get())).text();
            } catch (JsonEditException e) {
                throw new WebException(409, "sounds.json in that pack cannot be changed: " + e.getMessage());
            }
        }
        String revision = files.write(target, text, before, workspace.author(), time);
        return Optional.of(new EditorWorkspace.Written(target, null, null, false, text, before, revision));
    }

    private static Optional<JsonEdit> soundEdit(JsonObject events, TbId id, Sound sound) {
        String name = id.path();
        if (sound != null && !events.has(name)) return Optional.of(new JsonEdit.Insert(JsonPath.ROOT, events.size(), name, event(id, sound)));
        if (!ours(events.get(name), id)) return Optional.empty();
        if (sound == null) return Optional.of(new JsonEdit.Remove(JsonPath.of(name)));
        JsonElement one = events.getAsJsonObject(name).getAsJsonArray("sounds").get(0);
        if (sound.seconds() <= STREAM_SECONDS || one.isJsonObject() && one.getAsJsonObject().has("stream")) return Optional.empty();
        JsonPath path = JsonPath.of(name, "sounds").index(0);
        return Optional.of(one.isJsonObject() ? new JsonEdit.Insert(path, one.getAsJsonObject().size(), "stream", new JsonPrimitive(true))
                : new JsonEdit.Set(path, event(id, sound).getAsJsonArray("sounds").get(0)));
    }

    private static JsonObject event(TbId id, Sound sound) {
        JsonObject entry = new JsonObject();
        JsonArray list = new JsonArray();
        JsonObject one = new JsonObject();
        one.addProperty("name", id.toString());
        if (sound.seconds() > STREAM_SECONDS) one.addProperty("stream", true);
        list.add(one);
        entry.add("sounds", list);
        return entry;
    }

    private static void prune(Path file) {
        Path folder = file.getParent();
        while (folder != null && folder.getParent() != null && folder.getParent().getParent() != null
                && !"assets".equals(String.valueOf(folder.getParent().getFileName()))) {
            try (Stream<Path> inside = Files.list(folder)) {
                if (inside.findAny().isPresent()) return;
            } catch (IOException e) {
                return;
            }
            try {
                Files.delete(folder);
            } catch (IOException e) {
                return;
            }
            folder = folder.getParent();
        }
    }

    private static boolean ours(JsonElement entry, TbId id) {
        if (entry == null || !entry.isJsonObject() || !entry.getAsJsonObject().has("sounds")) return false;
        JsonElement sounds = entry.getAsJsonObject().get("sounds");
        if (!sounds.isJsonArray() || sounds.getAsJsonArray().size() != 1) return false;
        JsonElement one = sounds.getAsJsonArray().get(0);
        String name = one.isJsonPrimitive() ? one.getAsString() : one.isJsonObject() && one.getAsJsonObject().has("name") ? one.getAsJsonObject().get("name").getAsString() : "";
        return name.equals(id.toString()) || id.namespace().equals("minecraft") && name.equals(id.path());
    }

    private JsonElement reload(List<EditorWorkspace.Written> written) {
        try {
            if (workspace.mode().equals("files")) {
                return WebJson.reload(new EditorWorkspace.Reload(true, "Press F3+T in game to reload resources.", 0, 0, 0));
            }
            return workspace.written(written).<JsonElement>map(WebJson::reload).orElse(JsonNull.INSTANCE);
        } catch (WebException e) {
            return WebJson.reload(new EditorWorkspace.Reload(false, "The file is saved. " + e.getMessage(), 0, 0, 0));
        }
    }

    static Picture picture(byte[] bytes, boolean strict) throws WebException {
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8) {
            throw new WebException(400, "This is a JPEG picture. Minecraft reads PNG only: save it as PNG first");
        }
        if (bytes.length >= 4 && new String(bytes, 0, 4, StandardCharsets.ISO_8859_1).equals("RIFF")) {
            throw new WebException(400, "This is a WebP picture. Minecraft reads PNG only: save it as PNG first");
        }
        if (bytes.length >= 3 && new String(bytes, 0, 3, StandardCharsets.ISO_8859_1).equals("GIF")) {
            throw new WebException(400, "This is a GIF picture. Minecraft reads PNG only: save it as PNG first");
        }
        if (bytes.length < 33 || !java.util.Arrays.equals(bytes, 0, 8, PNG, 0, 8)
                || !new String(bytes, 12, 4, StandardCharsets.ISO_8859_1).equals("IHDR")) {
            throw new WebException(400, "This is not a PNG picture");
        }
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        int width = buffer.getInt(16);
        int height = buffer.getInt(20);
        if (width <= 0 || height <= 0) throw new WebException(400, "This PNG has no size");
        if (strict && (width > MAX_SIDE || height > MAX_SIDE)) {
            throw new WebException(400, "This picture is " + width + "×" + height + ". Keep pictures at " + MAX_SIDE + " pixels a side or smaller");
        }
        if (strict && !new String(bytes, bytes.length - 8, 4, StandardCharsets.ISO_8859_1).equals("IEND")) {
            throw new WebException(400, "This PNG is cut short. Save it again");
        }
        return new Picture(width, height);
    }

    static Sound sound(byte[] bytes) throws WebException {
        String start = bytes.length >= 4 ? new String(bytes, 0, 4, StandardCharsets.ISO_8859_1) : "";
        if (start.equals("RIFF")) throw new WebException(400, "This is a WAV file. Minecraft plays Ogg Vorbis only: export it as .ogg (Ogg Vorbis) first");
        if (start.equals("fLaC")) throw new WebException(400, "This is a FLAC file. Minecraft plays Ogg Vorbis only: export it as .ogg (Ogg Vorbis) first");
        if (start.startsWith("ID3") || bytes.length >= 2 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xe0) == 0xe0) {
            throw new WebException(400, "This is an MP3 file. Minecraft plays Ogg Vorbis only: export it as .ogg (Ogg Vorbis) first");
        }
        if (!start.equals("OggS") || bytes.length < 58) throw new WebException(400, "This is not an Ogg sound");
        String codec = new String(bytes, 28, 8, StandardCharsets.ISO_8859_1);
        if (codec.equals("OpusHead")) {
            throw new WebException(400, "This is Ogg Opus. Minecraft plays Ogg Vorbis only: export it again as Ogg Vorbis");
        }
        if (bytes[28] != 1 || !codec.substring(1, 7).equals("vorbis")) throw new WebException(400, "This Ogg file is not Vorbis sound");
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int channels = bytes[39] & 0xff;
        int rate = buffer.getInt(40);
        if (channels < 1 || rate <= 0) throw new WebException(400, "This Ogg Vorbis file has no sound in it");
        long granule = 0;
        for (int at = bytes.length - 27; at >= 0; at--) {
            if (bytes[at] == 'O' && bytes[at + 1] == 'g' && bytes[at + 2] == 'g' && bytes[at + 3] == 'S') {
                granule = buffer.getLong(at + 6);
                break;
            }
        }
        return new Sound(channels, rate, granule > 0 ? granule / (double) rate : 0);
    }
}
