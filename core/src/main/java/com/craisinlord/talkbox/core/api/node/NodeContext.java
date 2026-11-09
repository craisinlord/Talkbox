package com.craisinlord.talkbox.core.api.node;

import com.craisinlord.talkbox.core.api.logic.TalkboxActionContext;
import java.util.Set;
import java.util.UUID;

public interface NodeContext extends TalkboxActionContext {
    UUID conversation();

    String node();

    Set<String> links();
}
