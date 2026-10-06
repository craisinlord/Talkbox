package com.craisinlord.talkbox.core.server;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class EditorWorker<E> {
    interface Host<E> {
        void released(E subject);

        boolean continues(E subject, int request);

        void broken(E subject, int request);
    }

    private final TalkboxServer server;
    private final BooleanSupplier inline;
    private final Host<E> host;
    private ExecutorService own;
    private Runnable beforeWork = () -> {};

    EditorWorker(TalkboxServer server, BooleanSupplier inline, Host<E> host) {
        this.server = Objects.requireNonNull(server, "server");
        this.inline = Objects.requireNonNull(inline, "inline");
        this.host = Objects.requireNonNull(host, "host");
    }

    void beforeWork(Runnable step) {
        beforeWork = step;
    }

    <T> void work(E subject, Supplier<T> job, Consumer<T> done, int request) {
        ExecutorService executor = executor();
        Runnable run = () -> {
            T result = null;
            Throwable failure = null;
            try {
                beforeWork.run();
                result = job.get();
            } catch (Throwable e) {
                failure = e;
            }
            T value = result;
            Throwable error = failure;
            Runnable finish = () -> finish(subject, value, error, done, request);
            if (executor == null) {
                finish.run();
            } else {
                server.platform().runOnServerThread(finish);
            }
        };
        if (executor == null) {
            run.run();
            return;
        }
        try {
            executor.execute(run);
        } catch (RejectedExecutionException e) {
            host.released(subject);
            host.broken(subject, request);
        }
    }

    private <T> void finish(E subject, T value, Throwable error, Consumer<T> done, int request) {
        host.released(subject);
        if (!host.continues(subject, request)) {
            return;
        }
        if (error != null) {
            server.platform().log().error("Talkbox editor failed", error);
            host.broken(subject, request);
            return;
        }
        try {
            done.accept(value);
        } catch (RuntimeException e) {
            host.released(subject);
            server.platform().log().error("Talkbox editor failed", e);
            host.broken(subject, request);
        }
    }

    private ExecutorService executor() {
        if (inline.getAsBoolean()) {
            return null;
        }
        if (server.options().ioExecutor() != null) {
            return server.options().ioExecutor();
        }
        if (own == null) {
            own = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "Talkbox Editor");
                thread.setDaemon(true);
                return thread;
            });
        }
        return own;
    }

    void stop() {
        if (own != null) {
            own.shutdownNow();
            own = null;
        }
    }
}
