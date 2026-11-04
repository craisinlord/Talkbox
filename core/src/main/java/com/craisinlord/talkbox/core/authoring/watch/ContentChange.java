package com.craisinlord.talkbox.core.authoring.watch;

import com.craisinlord.talkbox.core.api.TbId;
import java.nio.file.Path;

public record ContentChange(WatchedRoot root, String pack, String category, TbId id, Path file, boolean deleted, boolean structural) {
    public static ContentChange structural(WatchedRoot root, Path path) {
        return new ContentChange(root, null, null, null, path, false, true);
    }

    public static ContentChange file(WatchedRoot root, String pack, String category, TbId id, Path file, boolean deleted) {
        return new ContentChange(root, pack, category, id, file, deleted, false);
    }

    public String describe() {
        if (structural) {
            return file == null ? "folder change" : "folder " + file.getFileName();
        }
        return category + " " + id + (deleted ? " (deleted)" : "");
    }
}
