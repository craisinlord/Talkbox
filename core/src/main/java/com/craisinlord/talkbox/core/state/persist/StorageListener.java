package com.craisinlord.talkbox.core.state.persist;

@FunctionalInterface
public interface StorageListener {
    StorageListener NONE = event -> {
    };

    void onEvent(StorageEvent event);
}
