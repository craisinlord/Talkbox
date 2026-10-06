package com.craisinlord.talkbox.core.net.message;

public interface Sequenced extends SessionScoped {
    int seq();

    boolean answers(PromptKind kind);
}
