package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.platform.TbLog;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class WebServer implements AutoCloseable {
    public static final String TOKEN_HEADER = "x-talkbox-token";
    static final String API = "/api/";
    private static final String ADDRESS = "127.0.0.1";
    private static final int THREADS = 12;
    private static final int WAITING = 32;
    private static final int HEAD_TIMEOUT_MILLIS = 3_000;
    private static final int READ_TIMEOUT_MILLIS = 10_000;
    private static final long REQUEST_MILLIS = 30_000;
    private static final long MAX_AGE_MILLIS = 60_000;
    private static final int SWEEP_SECONDS = 5;
    private static final int DRAIN_TIMEOUT_MILLIS = 1_000;
    private static final long CODE_MILLIS = 600_000;
    private static final int MAX_CODES = 16;
    private static final String CODE_MARK = "c-";
    private static final String SESSION = "session";
    private static final int MAX_SESSION = 1_024;
    private static final long MAX_DRAIN = 2L * WebRequest.MAX_BODY;
    private static final String GONE = "This page is no longer connected. Open the editor again from the game or the command line.";
    private static final int TOKEN_BYTES = 32;

    private final ServerSocket socket;
    private final WebAssets assets;
    private final WebEditor editor;
    private final TbLog log;
    private final String token;
    private final String host;
    private final String origin;
    private final ThreadPoolExecutor workers;
    private final ScheduledExecutorService sweeper;
    private final Map<Socket, Long> open = new ConcurrentHashMap<>();
    private final Map<String, Code> codes = new LinkedHashMap<>();

    private record Code(long made, boolean once) {}

    private WebServer(ServerSocket socket, WebAssets assets, WebEditor editor, TbLog log) {
        this.socket = socket;
        this.assets = assets;
        this.editor = editor;
        this.log = log;
        this.token = secret();
        this.host = ADDRESS + ':' + socket.getLocalPort();
        this.origin = "http://" + host;
        this.workers = new ThreadPoolExecutor(THREADS, THREADS, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(WAITING),
                task -> daemon(task, "Talkbox Editor Page"));
        this.workers.allowCoreThreadTimeOut(true);
        this.sweeper = Executors.newSingleThreadScheduledExecutor(task -> daemon(task, "Talkbox Editor Page Sweeper"));
        this.sweeper.scheduleWithFixedDelay(this::sweep, SWEEP_SECONDS, SWEEP_SECONDS, TimeUnit.SECONDS);
    }

    public static WebServer start(int port, EditorWorkspace workspace, TbLog log) throws IOException {
        Objects.requireNonNull(workspace, "workspace");
        WebAssets assets = WebAssets.load();
        ServerSocket socket = new ServerSocket();
        try {
            socket.setReuseAddress(!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"));
            socket.bind(new InetSocketAddress(InetAddress.getByAddress(ADDRESS, new byte[] {127, 0, 0, 1}), port), WAITING);
        } catch (IOException | RuntimeException e) {
            socket.close();
            throw e;
        }
        WebServer server = new WebServer(socket, assets, new WebEditor(workspace), log);
        daemon(server::accept, "Talkbox Editor Page Listener").start();
        return server;
    }

    public String address(boolean once) {
        String code = secret();
        synchronized (codes) {
            while (codes.size() >= MAX_CODES) {
                codes.remove(codes.keySet().iterator().next());
            }
            codes.put(code, new Code(System.nanoTime(), once));
        }
        return origin + "/#" + CODE_MARK + code;
    }

    private static String secret() {
        byte[] secret = new byte[TOKEN_BYTES];
        new SecureRandom().nextBytes(secret);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
    }

    private WebResponse session(byte[] body) throws WebException {
        String code = WebBody.of(body).text("code");
        boolean valid;
        synchronized (codes) {
            Code found = codes.get(code);
            valid = found != null && (!found.once() || System.nanoTime() - found.made() < CODE_MILLIS * 1_000_000L);
            if (found != null && found.once()) {
                codes.remove(code);
            }
        }
        if (!valid) {
            return WebResponse.error(401, GONE);
        }
        JsonObject json = new JsonObject();
        json.addProperty("token", token);
        return WebResponse.json(json);
    }

    private void sweep() {
        long now = System.nanoTime();
        open.forEach((client, since) -> {
            if (now - since > MAX_AGE_MILLIS * 1_000_000L) {
                open.remove(client);
                close(client);
            }
        });
    }

    public String origin() {
        return origin;
    }

    public boolean isOpen() {
        return !socket.isClosed();
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            log.debug("Talkbox editor page did not close cleanly: " + e.getMessage());
        }
        workers.shutdownNow();
        sweeper.shutdownNow();
        open.keySet().forEach(WebServer::close);
        open.clear();
    }

    private static Thread daemon(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }

    private void accept() {
        while (!socket.isClosed()) {
            Socket client;
            try {
                client = socket.accept();
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    log.warn("Talkbox editor page stopped: " + e.getMessage());
                    close();
                }
                return;
            }
            open.put(client, System.nanoTime());
            try {
                workers.execute(() -> serve(client));
            } catch (RejectedExecutionException e) {
                open.remove(client);
                close(client);
            }
        }
    }

    private void serve(Socket client) {
        try {
            client.setSoTimeout(HEAD_TIMEOUT_MILLIS);
            InputStream in = new BufferedInputStream(new Deadline(client.getInputStream(), REQUEST_MILLIS));
            OutputStream out = new BufferedOutputStream(client.getOutputStream());
            WebResponse response;
            boolean body = true;
            boolean unread = true;
            try {
                WebRequest.Head head = WebRequest.head(in);
                client.setSoTimeout(READ_TIMEOUT_MILLIS);
                body = !head.method().equals("HEAD");
                Optional<WebResponse> refused = refused(head);
                unread = refused.isPresent() && head.length() > 0;
                response = refused.isPresent() ? refused.get() : answer(head.body(in));
            } catch (WebRequest.Refused e) {
                response = WebResponse.error(e.status(), e.getMessage());
            }
            response.write(out, body);
            if (unread) {
                client.shutdownOutput();
                client.setSoTimeout(DRAIN_TIMEOUT_MILLIS);
                drain(in);
            }
        } catch (IOException e) {
            log.debug("Talkbox editor page request failed: " + e.getMessage());
        } catch (RuntimeException | LinkageError e) {
            log.error("Talkbox editor page request failed", e);
        } finally {
            open.remove(client);
            close(client);
        }
    }

    private static void drain(InputStream in) throws IOException {
        byte[] buffer = new byte[16_384];
        long left = MAX_DRAIN;
        for (int read = in.read(buffer); read >= 0 && left > 0; read = in.read(buffer)) {
            left -= read;
        }
    }

    private Optional<WebResponse> refused(WebRequest.Head head) {
        if (!host.equals(head.header("host").orElse(""))) {
            return Optional.of(WebResponse.error(403, "Wrong address"));
        }
        if (!head.path().startsWith(API)) {
            return head.method().equals("GET") || head.method().equals("HEAD") ? Optional.empty() : Optional.of(WebResponse.error(405, "Not possible"));
        }
        if (!head.header("origin").map(origin::equals).orElse(true)
                || !head.header("sec-fetch-site").map(site -> site.equals("same-origin")).orElse(true)) {
            return Optional.of(WebResponse.error(403, "Only the editor page may ask that"));
        }
        boolean session = head.path().equals(API + SESSION) && head.method().equals("POST");
        if (session ? head.length() > MAX_SESSION : !isToken(head.header(TOKEN_HEADER).orElse(""))) {
            return Optional.of(WebResponse.error(401, GONE));
        }
        if (head.method().equals("POST") && !head.header("content-type").map(type -> type.startsWith("application/json")).orElse(false)) {
            return Optional.of(WebResponse.error(400, "Not a request this page sends"));
        }
        return Optional.empty();
    }

    private WebResponse answer(WebRequest request) {
        String path = request.path();
        if (!path.startsWith(API)) {
            return assets.find(path).orElseGet(() -> WebResponse.error(404, "Not found"));
        }
        try {
            if (path.equals(API + SESSION) && request.method().equals("POST")) {
                return session(request.body());
            }
            return editor.answer(request.method(), path.substring(API.length()), request.body());
        } catch (WebException e) {
            return WebResponse.error(e.status(), e.getMessage());
        } catch (RuntimeException | LinkageError | StackOverflowError e) {
            log.error("Talkbox editor page could not answer " + path, e);
            return WebResponse.error(500, "Something went wrong; see the log");
        }
    }

    private boolean isToken(String sent) {
        return MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }

    private static void close(Socket client) {
        try {
            client.close();
        } catch (IOException e) {
            return;
        }
    }

    private static final class Deadline extends InputStream {
        private final InputStream in;
        private final long until;

        Deadline(InputStream in, long millis) {
            this.in = in;
            this.until = System.nanoTime() + millis * 1_000_000L;
        }

        private void check() throws IOException {
            if (System.nanoTime() - until > 0) {
                throw new IOException("The request took too long");
            }
        }

        @Override
        public int read() throws IOException {
            check();
            return in.read();
        }

        @Override
        public int read(byte[] into, int offset, int length) throws IOException {
            check();
            return in.read(into, offset, length);
        }
    }
}
