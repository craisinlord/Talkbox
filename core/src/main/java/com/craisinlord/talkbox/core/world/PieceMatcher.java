package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record PieceMatcher(List<TbId> ids, List<String> prefixes) {
    public static final String WILDCARD = "*";
    public static final String DEFAULT_NAMESPACE = "minecraft";

    public PieceMatcher {
        ids = List.copyOf(Objects.requireNonNull(ids, "ids"));
        prefixes = List.copyOf(Objects.requireNonNull(prefixes, "prefixes"));
        if (ids.isEmpty() && prefixes.isEmpty()) {
            throw new IllegalArgumentException("A piece matcher needs at least one template id or prefix");
        }
    }

    public static PieceMatcher parse(String text) {
        return of(List.of(text));
    }

    public static PieceMatcher of(List<String> texts) {
        List<TbId> ids = new ArrayList<>();
        List<String> prefixes = new ArrayList<>();
        for (String raw : texts) {
            String text = raw == null ? "" : raw.trim();
            if (text.contains(WILDCARD)) {
                prefixes.add(prefix(text));
            } else {
                ids.add(TbId.parse(text, DEFAULT_NAMESPACE));
            }
        }
        return new PieceMatcher(ids, prefixes);
    }

    private static String prefix(String text) {
        int star = text.indexOf(WILDCARD);
        if (star != text.length() - 1) {
            throw new IllegalArgumentException("'" + text + "' may only have one * and it must come last");
        }
        String head = text.substring(0, star);
        int colon = head.indexOf(':');
        if (colon < 0) {
            throw new IllegalArgumentException("The prefix '" + text + "' needs a namespace, like \"mymod:rooms/*\"");
        }
        String namespace = head.substring(0, colon);
        String path = head.substring(colon + 1);
        if (!TbId.isValidNamespace(namespace) || !path.isEmpty() && !TbId.isValidPath(path)) {
            throw new IllegalArgumentException("'" + text + "' is not a valid template prefix");
        }
        return head;
    }

    public boolean matches(TbId template) {
        if (template == null) {
            return false;
        }
        if (ids.contains(template)) {
            return true;
        }
        String text = template.toString();
        for (String prefix : prefixes) {
            if (text.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        List<String> parts = new ArrayList<>();
        ids.forEach(id -> parts.add(id.toString()));
        prefixes.forEach(prefix -> parts.add(prefix + WILDCARD));
        return parts.size() == 1 ? parts.get(0) : parts.toString();
    }
}
