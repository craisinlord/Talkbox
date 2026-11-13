package com.craisinlord.talkbox.core.respawn;

public enum RespawnResult {
    SPAWNED("is back"),
    NOT_LOADED("will return when its place is loaded"),
    BLOCKED("has no free space to return to"),
    BUSY("is still dying"),
    EXISTS("is already alive"),
    INVALID("could not be rebuilt; see the server log");

    private final String text;

    RespawnResult(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }
}
