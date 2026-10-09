package com.craisinlord.talkbox.client.screen;

public interface ConversationIntents {
    void advance();

    void fastForward(boolean held);

    void select(int index);

    void moveChoice(int delta);

    void choose(int index);

    void submitInput(String text);

    void toggleBacklog();

    void close();

    void offerHandIn(int count);

    default boolean canEdit() {
        return false;
    }

    default void edit() {}
}
