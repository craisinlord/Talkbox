package com.craisinlord.talkbox.client;

public interface ClientInputSink {
    ClientInputSink NONE = new ClientInputSink() {};

    default void onAdvance() {}

    default void onAdvanceHeld(boolean held) {}

    default void onJournal() {}

    default void onBacklog() {}

    default void onSkipPressed() {}

    default void onSettings() {}

    default void onEdit() {}
}
