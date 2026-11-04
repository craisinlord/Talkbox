package com.craisinlord.talkbox.core.editor.web;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

record WebRequest(String method, String path, byte[] body) {
    static final int MAX_HEAD = 16_384;
    static final int MAX_BODY = 8 * 1024 * 1024;

    static final class Refused extends IOException {
        private static final long serialVersionUID = 1L;
        private final int status;

        Refused(int status, String message) {
            super(message);
            this.status = status;
        }

        int status() {
            return status;
        }
    }

    record Head(String method, String path, Map<String, String> headers, int length) {
        Optional<String> header(String name) {
            return Optional.ofNullable(headers.get(name));
        }

        WebRequest body(InputStream in) throws IOException {
            byte[] body = in.readNBytes(length);
            if (body.length != length) {
                throw new EOFException("The body ended early");
            }
            return new WebRequest(method, path, body);
        }
    }

    static Head head(InputStream in) throws IOException {
        String[] lines = headText(in).split("\r\n", -1);
        String[] first = lines[0].split(" ", -1);
        if (first.length != 3 || !first[2].startsWith("HTTP/1.") || !first[1].startsWith("/")) {
            throw strange();
        }
        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon <= 0 || lines[i].charAt(0) == ' ' || lines[i].charAt(0) == '\t') {
                throw strange();
            }
            String name = lines[i].substring(0, colon).toLowerCase(Locale.ROOT);
            if (headers.put(name, lines[i].substring(colon + 1).strip()) != null) {
                throw strange();
            }
        }
        if (headers.containsKey("transfer-encoding")) {
            throw strange();
        }
        return new Head(first[0], first[1], Collections.unmodifiableMap(headers), length(headers.get("content-length")));
    }

    private static Refused strange() {
        return new Refused(400, "Not a request this page sends");
    }

    private static int length(String value) throws Refused {
        if (value == null) {
            return 0;
        }
        if (!value.matches("[0-9]{1,10}")) {
            throw strange();
        }
        long length = Long.parseLong(value);
        if (length > MAX_BODY) {
            throw new Refused(413, "That is too much at once");
        }
        return (int) length;
    }

    private static String headText(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int end = 0;
        while (end < 4) {
            int next = in.read();
            if (next < 0) {
                throw new EOFException("The request ended early");
            }
            if (head.size() >= MAX_HEAD) {
                throw new Refused(431, "The request is too long");
            }
            head.write(next);
            char wanted = end % 2 == 0 ? '\r' : '\n';
            end = next == wanted ? end + 1 : next == '\r' ? 1 : 0;
        }
        String text = head.toString(StandardCharsets.ISO_8859_1);
        return text.substring(0, text.length() - 4);
    }
}
