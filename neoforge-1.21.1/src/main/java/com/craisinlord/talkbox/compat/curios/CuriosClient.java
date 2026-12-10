package com.craisinlord.talkbox.compat.curios;

import com.craisinlord.talkbox.client.entity.NpcBodyLayers;
import top.theillusivec4.curios.client.render.CuriosLayer;

final class CuriosClient {
    private CuriosClient() {}

    static void register() {
        NpcBodyLayers.add(CuriosLayer::new);
    }
}
