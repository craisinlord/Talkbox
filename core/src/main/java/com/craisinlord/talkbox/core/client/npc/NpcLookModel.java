package com.craisinlord.talkbox.core.client.npc;

import com.craisinlord.talkbox.core.net.message.NpcLookMessage;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class NpcLookModel {
    private final Map<String, NpcLookMessage> looks = new LinkedHashMap<>();

    public void apply(NpcLookMessage message) {
        if (message.npc().kind() != NpcHandle.Kind.ENTITY || message.isClear()) {
            looks.remove(message.npc().handle());
        } else {
            looks.put(message.npc().handle(), message);
        }
    }

    public Optional<NpcLook> look(String handle) {
        return Optional.ofNullable(looks.get(handle)).map(NpcLookMessage::look);
    }

    public Collection<NpcLookMessage> all() {
        return Collections.unmodifiableCollection(looks.values());
    }

    public void clear() {
        looks.clear();
    }
}
