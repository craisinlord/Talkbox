package com.craisinlord.talkbox.core.authoring.watch;

import java.io.IOException;
import java.util.List;

public interface FileEventSource extends AutoCloseable {
    List<FileChange> drain();

    boolean isOpen();

    @Override
    void close();

    @FunctionalInterface
    interface Factory {
        FileEventSource open(List<WatchedRoot> roots) throws IOException;
    }
}
