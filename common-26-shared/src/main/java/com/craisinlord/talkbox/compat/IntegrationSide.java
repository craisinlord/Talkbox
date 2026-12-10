package com.craisinlord.talkbox.compat;

public final class IntegrationSide {
    private static volatile boolean client;

    private IntegrationSide() {}

    public static void client(boolean value) {
        client = value;
    }

    public static boolean client() {
        return client;
    }
}
