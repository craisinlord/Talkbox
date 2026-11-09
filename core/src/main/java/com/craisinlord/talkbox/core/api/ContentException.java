package com.craisinlord.talkbox.core.api;

public class ContentException extends Exception {
    private final String location;
    private final String rawMessage;

    public ContentException(String location, String message) {
        super(location == null || location.isEmpty() ? message : location + ": " + message);
        this.location = location;
        this.rawMessage = message;
    }

    public ContentException(String location, String message, Throwable cause) {
        super(location == null || location.isEmpty() ? message : location + ": " + message, cause);
        this.location = location;
        this.rawMessage = message;
    }

    public String location() {
        return location;
    }

    public String rawMessage() {
        return rawMessage;
    }
}
