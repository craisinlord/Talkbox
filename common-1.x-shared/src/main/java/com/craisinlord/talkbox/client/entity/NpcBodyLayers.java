package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

public final class NpcBodyLayers {
    private static final List<Function<NpcBodyRenderer, RenderLayer<TalkboxNpcEntity, NpcPlayerModel>>> FACTORIES = new CopyOnWriteArrayList<>();

    private NpcBodyLayers() {}

    public static void add(Function<NpcBodyRenderer, RenderLayer<TalkboxNpcEntity, NpcPlayerModel>> factory) {
        FACTORIES.add(factory);
    }

    static void applyTo(NpcBodyRenderer renderer) {
        for (Function<NpcBodyRenderer, RenderLayer<TalkboxNpcEntity, NpcPlayerModel>> factory : FACTORIES) {
            RenderLayer<TalkboxNpcEntity, NpcPlayerModel> layer = factory.apply(renderer);
            if (layer != null) {
                renderer.addExtraLayer(layer);
            }
        }
    }
}
