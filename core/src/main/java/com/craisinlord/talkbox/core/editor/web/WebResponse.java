package com.craisinlord.talkbox.core.editor.web;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

record WebResponse(int status, String type, byte[] body) {
    static final String JSON = "application/json; charset=utf-8";
    private static final String POLICY = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; media-src data:; "
            + "connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";
    private static final Map<Integer, String> REASONS = Map.of(200, "OK", 400, "Bad Request", 401, "Unauthorized", 403, "Forbidden",
            404, "Not Found", 405, "Method Not Allowed", 409, "Conflict", 413, "Content Too Large", 503, "Service Unavailable");

    WebResponse {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(body, "body");
    }

    static WebResponse json(JsonObject json) {
        return json(200, json);
    }

    static WebResponse error(int status, String message) {
        JsonObject json = new JsonObject();
        json.addProperty("error", message);
        return json(status, json);
    }

    static WebResponse png(byte[] bytes) {
        return new WebResponse(200, "image/png", bytes);
    }

    static WebResponse ogg(byte[] bytes) {
        return new WebResponse(200, "audio/ogg", bytes);
    }

    private static WebResponse json(int status, JsonObject json) {
        return new WebResponse(status, JSON, json.toString().getBytes(StandardCharsets.UTF_8));
    }

    void write(OutputStream out, boolean withBody) throws IOException {
        String head = "HTTP/1.1 " + status + ' ' + REASONS.getOrDefault(status, "Error") + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n"
                + "Cache-Control: no-store\r\n"
                + "Content-Security-Policy: " + POLICY + "\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "X-Frame-Options: DENY\r\n"
                + "Referrer-Policy: no-referrer\r\n"
                + "Cross-Origin-Opener-Policy: same-origin\r\n"
                + "Cross-Origin-Resource-Policy: same-origin\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        if (withBody) {
            out.write(body);
        }
        out.flush();
    }
}
