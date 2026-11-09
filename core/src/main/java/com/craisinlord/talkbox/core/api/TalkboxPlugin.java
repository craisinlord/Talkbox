package com.craisinlord.talkbox.core.api;

public interface TalkboxPlugin {
    String modId();

    void register(TalkboxRegistrar talkbox);
}
