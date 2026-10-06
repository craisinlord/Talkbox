package com.craisinlord.talkbox.core.net.message;

public interface Prompt extends SessionScoped {
    int seq();

    PromptKind promptKind();
}
