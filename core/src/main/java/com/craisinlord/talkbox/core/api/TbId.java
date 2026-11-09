package com.craisinlord.talkbox.core.api;

import java.util.Objects;

public record TbId(String namespace, String path) implements Comparable<TbId> {
    public static final String DEFAULT_NAMESPACE = "talkbox";

    public TbId {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!isValidNamespace(namespace)) {
            throw new IllegalArgumentException("Invalid namespace '" + namespace + "'");
        }
        if (!isValidPath(path)) {
            throw new IllegalArgumentException("Invalid path '" + path + "'");
        }
    }

    public static TbId of(String namespace, String path) {
        return new TbId(namespace, path);
    }

    public static TbId talkbox(String path) {
        return new TbId(DEFAULT_NAMESPACE, path);
    }

    public static TbId parse(String value) {
        return parse(value, DEFAULT_NAMESPACE);
    }

    public static TbId parse(String value, String defaultNamespace) {
        Objects.requireNonNull(value, "value");
        int colon = value.indexOf(':');
        if (colon < 0) {
            return new TbId(defaultNamespace, value);
        }
        return new TbId(value.substring(0, colon), value.substring(colon + 1));
    }

    public static TbId tryParse(String value, String defaultNamespace) {
        if (value == null) {
            return null;
        }
        try {
            return parse(value, defaultNamespace);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static boolean isValidNamespace(String namespace) {
        if (namespace.isEmpty()) {
            return false;
        }
        for (int i = 0; i < namespace.length(); i++) {
            char c = namespace.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')) {
                return false;
            }
        }
        return true;
    }

    public static boolean isValidPath(String path) {
        if (path.isEmpty()) {
            return false;
        }
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    public TbId withPath(String newPath) {
        return new TbId(namespace, newPath);
    }

    public TbId withPrefix(String prefix) {
        return new TbId(namespace, prefix + path);
    }

    @Override
    public int compareTo(TbId other) {
        int result = namespace.compareTo(other.namespace);
        return result != 0 ? result : path.compareTo(other.path);
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
