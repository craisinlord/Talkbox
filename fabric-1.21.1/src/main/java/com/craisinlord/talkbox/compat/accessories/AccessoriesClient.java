package com.craisinlord.talkbox.compat.accessories;

import com.craisinlord.talkbox.client.entity.NpcBodyLayers;
import io.wispforest.accessories.client.AccessoriesRenderLayer;

final class AccessoriesClient {
    private AccessoriesClient() {}

    static void register() {
        NpcBodyLayers.add(AccessoriesRenderLayer::new);
    }
}
