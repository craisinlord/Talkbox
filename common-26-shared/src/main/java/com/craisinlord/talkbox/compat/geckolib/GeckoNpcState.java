package com.craisinlord.talkbox.compat.geckolib;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.item.ItemStackRenderState;

final class GeckoNpcState implements GeoRenderState {
    private final Map<DataTicket<?>, Object> data = new HashMap<>();
    final ItemStackRenderState rightItem = new ItemStackRenderState();
    final ItemStackRenderState leftItem = new ItemStackRenderState();
    GeckoNpcRenderer renderer;
    boolean invisible;
    float scale = 1f;
    float bodyYaw;
    float headYaw;
    float headPitch;
    float fallenDegrees;
    String gesture = "";
    float gestureWeight;

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return data;
    }
}
