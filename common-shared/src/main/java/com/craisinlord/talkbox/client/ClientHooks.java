package com.craisinlord.talkbox.client;

import com.craisinlord.talkbox.client.resource.ClientContentCategory;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Map;

public interface ClientHooks {
    ClientHooks NONE = new ClientHooks() {};

    default void onClientContentReload(Map<ClientContentCategory, Map<TbId, String>> content) {}

    default void onPayload(byte[] frame) {}

    default void onClientTick() {}

    default void onRenderFrame(float partialTick) {}

    default void onDisconnect() {}
}
