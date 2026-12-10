package com.craisinlord.talkbox.core.editor.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

final class WebAssets {
    static final String FOLDER = "/talkbox/editor/";
    static final String INDEX = "index.html";
    private static final String LIST = "files.txt";
    private static final Pattern NAME = Pattern.compile("[a-z0-9-]+(\\.html|\\.css|\\.js|\\.svg|\\.schema\\.json)");
    private static final Pattern DOC = Pattern.compile("[a-z0-9-]{1,64}");
    private static final Map<String, String> TYPES = Map.of(".html", "text/html; charset=utf-8", ".css", "text/css; charset=utf-8",
            ".js", "text/javascript; charset=utf-8", ".svg", "image/svg+xml", ".json", "application/json; charset=utf-8");

    private final Map<String, WebResponse> loaded = new LinkedHashMap<>();

    private WebAssets() {}

    static WebAssets load() throws IOException {
        WebAssets assets = new WebAssets();
        for (String file : names()) {
            assets.loaded.put(file, new WebResponse(200, TYPES.get(file.substring(file.lastIndexOf('.'))), read(file)));
        }
        return assets;
    }

    static List<String> names() throws IOException {
        List<String> names = new String(read(LIST), StandardCharsets.UTF_8).lines().map(String::strip).filter(name -> !name.isEmpty()).toList();
        for (String name : names) {
            if (!NAME.matcher(name).matches()) {
                throw new IOException("The editor page has a file named " + name);
            }
        }
        if (!names.contains(INDEX)) {
            throw new IOException("The editor page is missing " + INDEX);
        }
        return names;
    }

    private static byte[] read(String file) throws IOException {
        try (InputStream in = WebAssets.class.getResourceAsStream(FOLDER + file)) {
            if (in == null) {
                throw new IOException("The editor page is missing " + file);
            }
            return in.readAllBytes();
        }
    }

    static Optional<String> doc(String name) throws IOException {
        if (!DOC.matcher(name).matches()) return Optional.empty();
        try (InputStream in = WebAssets.class.getResourceAsStream(FOLDER + "docs/" + name + ".md")) {
            return in == null ? Optional.empty() : Optional.of(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    Optional<WebResponse> find(String path) {
        return Optional.ofNullable(loaded.get(path.equals("/") ? INDEX : path.substring(1)));
    }
}
