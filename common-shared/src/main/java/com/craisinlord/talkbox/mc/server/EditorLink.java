package com.craisinlord.talkbox.mc.server;

import java.net.URI;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class EditorLink {
    private static final Pattern LOCAL = Pattern.compile("http://127\\.0\\.0\\.1:[0-9]{1,5}/#[A-Za-z0-9_-]+");
    private static volatile Consumer<URI> prompt;

    private EditorLink() {}

    public static void promptWith(Consumer<URI> made) {
        prompt = made;
    }

    static boolean ask(String address) {
        Consumer<URI> current = prompt;
        if (current == null || !LOCAL.matcher(address).matches()) {
            return false;
        }
        current.accept(URI.create(address));
        return true;
    }
}
