package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import java.util.Optional;

final class WebFiles {
    private WebFiles() {}

    static Optional<ContentFile> in(ContentSnapshot snapshot, String source, ContentKey key) {
        return snapshot.sources().stream().filter(each -> each.name().equals(source)).flatMap(each -> each.files(new ContentProblems()).stream())
                .filter(file -> file.category().equals(key.category()) && file.id().equals(key.id())).findFirst();
    }

    static Optional<String> read(ContentFile file) {
        try {
            return Optional.of(file.read());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
