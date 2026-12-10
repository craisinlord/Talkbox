package com.craisinlord.talkbox.compat.curios;

import com.craisinlord.talkbox.client.entity.NpcBodyLayers;
import net.neoforged.neoforge.client.renderstate.RenderStateExtensions;
import top.theillusivec4.curios.client.CuriosLayer;

final class CuriosClient {
    private CuriosClient() {}

    static void register() {
        NpcBodyLayers.extractor(RenderStateExtensions::onUpdateEntityRenderState);
        NpcBodyLayers.add(CuriosLayer::new);
    }
}
