package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.server.TalkboxServer;
import java.util.Objects;
import java.util.Optional;

public final class RunningServer {
    private static volatile TalkboxServer server;

    private RunningServer() {}

    public static void bind(TalkboxServer running) {
        server = Objects.requireNonNull(running, "running");
    }

    public static void unbind(TalkboxServer stopping) {
        if (server == stopping) {
            server = null;
        }
    }

    public static Optional<TalkboxServer> get() {
        return Optional.ofNullable(server).filter(TalkboxServer::isStarted);
    }
}
