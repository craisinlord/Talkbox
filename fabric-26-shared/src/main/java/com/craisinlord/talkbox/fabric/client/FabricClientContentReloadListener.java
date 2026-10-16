package com.craisinlord.talkbox.fabric.client;

import com.craisinlord.talkbox.client.ClientHooks;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.resource.ClientContentReloadListener;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.Identifier;

public final class FabricClientContentReloadListener extends ClientContentReloadListener
        implements IdentifiableResourceReloadListener {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("talkbox", "client_content");

    public FabricClientContentReloadListener() {
        super(() -> TalkboxClient.ready() ? TalkboxClient.state().hooks() : ClientHooks.NONE);
    }

    @Override
    public Identifier getFabricId() {
        return ID;
    }
}
