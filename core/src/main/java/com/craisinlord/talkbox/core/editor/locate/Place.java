package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.editor.json.JsonEdit;
import com.craisinlord.talkbox.core.editor.json.JsonEditException;
import com.craisinlord.talkbox.core.load.ContentKey;
import java.util.List;
import java.util.Objects;

public record Place(Kind kind, ContentKey file, String source, String text, String parameter, int uses, Memory memory, Edits edits) {
    public enum Kind { FILE, TEMPLATE, OVERRIDE, PARAMETER }

    public enum Memory { KEPT, ID_WRITTEN, KEPT_HERE, LOST }

    @FunctionalInterface
    public interface Edits {
        List<JsonEdit> to(String text) throws JsonEditException;
    }

    public Place {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(memory, "memory");
        Objects.requireNonNull(edits, "edits");
        parameter = parameter == null ? "" : parameter;
    }
}
