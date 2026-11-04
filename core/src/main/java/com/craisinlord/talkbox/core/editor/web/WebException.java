package com.craisinlord.talkbox.core.editor.web;

public final class WebException extends Exception {
    private static final long serialVersionUID = 1L;
    private final int status;

    public WebException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
