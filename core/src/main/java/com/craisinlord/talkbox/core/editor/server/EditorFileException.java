package com.craisinlord.talkbox.core.editor.server;

public final class EditorFileException extends Exception {
    private static final long serialVersionUID = 1L;

    private final boolean conflict;

    public EditorFileException(String message) {
        this(message, false);
    }

    private EditorFileException(String message, boolean conflict) {
        super(message);
        this.conflict = conflict;
    }

    static EditorFileException changed() {
        return new EditorFileException("The file was changed on disk", true);
    }

    public boolean isConflict() {
        return conflict;
    }
}
