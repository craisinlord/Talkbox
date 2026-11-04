package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import java.util.Locale;
import java.util.Objects;

public record ExportScope(Kind kind, String namespace, TbId dialogue) {
    public enum Kind { ALL, NAMESPACE, DIALOGUE }

    private static final ExportScope ALL = new ExportScope(Kind.ALL, null, null);

    public ExportScope {
        Objects.requireNonNull(kind, "kind");
    }

    public static ExportScope all() {
        return ALL;
    }

    public static ExportScope namespace(String namespace) {
        return new ExportScope(Kind.NAMESPACE, Objects.requireNonNull(namespace, "namespace"), null);
    }

    public static ExportScope dialogue(TbId dialogue) {
        return new ExportScope(Kind.DIALOGUE, dialogue.namespace(), Objects.requireNonNull(dialogue, "dialogue"));
    }

    public static ExportScope resolve(String raw, ContentSet content) {
        String text = raw == null ? "" : raw.strip();
        if (text.isEmpty() || text.equals("*") || text.equalsIgnoreCase("all")) {
            return ALL;
        }
        int colon = text.indexOf(':');
        if (colon < 0) {
            String namespace = text.toLowerCase(Locale.ROOT);
            if (hasNamespace(content, namespace)) {
                return namespace(namespace);
            }
            TbId fallback = TbId.tryParse(text, TbId.DEFAULT_NAMESPACE);
            if (fallback != null && content.dialogue(fallback).isPresent()) {
                return dialogue(fallback);
            }
            throw new IllegalArgumentException("No Talkbox content in namespace '" + text + "' and no dialogue with that id");
        }
        if (colon == text.length() - 1 || text.endsWith(":*")) {
            String namespace = text.substring(0, colon).toLowerCase(Locale.ROOT);
            if (hasNamespace(content, namespace)) {
                return namespace(namespace);
            }
            throw new IllegalArgumentException("No Talkbox content in namespace '" + namespace + "'");
        }
        TbId id = TbId.tryParse(text, TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            throw new IllegalArgumentException("'" + text + "' is not a valid id");
        }
        if (content.dialogue(id).isEmpty()) {
            throw new IllegalArgumentException("Unknown dialogue " + id);
        }
        return dialogue(id);
    }

    public boolean includes(TbId id) {
        if (id == null) {
            return false;
        }
        return switch (kind) {
            case ALL -> true;
            case NAMESPACE -> id.namespace().equals(namespace);
            case DIALOGUE -> id.equals(dialogue);
        };
    }

    public boolean includesNonDialogue(TbId id) {
        return kind != Kind.DIALOGUE && includes(id);
    }

    public String fileTag() {
        return switch (kind) {
            case ALL -> "all";
            case NAMESPACE -> sanitize(namespace);
            case DIALOGUE -> sanitize(dialogue.namespace() + "_" + dialogue.path());
        };
    }

    public String describe() {
        return switch (kind) {
            case ALL -> "all content";
            case NAMESPACE -> "namespace " + namespace;
            case DIALOGUE -> "dialogue " + dialogue;
        };
    }

    private static boolean hasNamespace(ContentSet content, String namespace) {
        for (String category : content.categories()) {
            for (TbId id : content.ids(category)) {
                if (id.namespace().equals(namespace)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String sanitize(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out.append(Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.' ? c : '_');
        }
        return out.toString();
    }
}
