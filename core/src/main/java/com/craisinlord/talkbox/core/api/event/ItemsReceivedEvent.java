package com.craisinlord.talkbox.core.api.event;

import java.util.List;
import java.util.UUID;

public interface ItemsReceivedEvent {
    UUID player();

    List<ReceivedItem> items();
}
