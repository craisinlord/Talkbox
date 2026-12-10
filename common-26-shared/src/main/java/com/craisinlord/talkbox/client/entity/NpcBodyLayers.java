package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class NpcBodyLayers {
    public interface Factory {
        RenderLayer<AvatarRenderState, NpcPlayerModel> create(NpcBodyRenderer renderer, EntityRendererProvider.Context context);
    }

    public interface Extractor {
        void extract(NpcBodyRenderer renderer, TalkboxNpcEntity entity, AvatarRenderState state);
    }

    private static final List<Factory> FACTORIES = new CopyOnWriteArrayList<>();
    private static final List<Extractor> EXTRACTORS = new CopyOnWriteArrayList<>();

    private NpcBodyLayers() {}

    public static void add(Factory factory) {
        FACTORIES.add(factory);
    }

    public static void extractor(Extractor extractor) {
        EXTRACTORS.add(extractor);
    }

    static void applyTo(NpcBodyRenderer renderer, EntityRendererProvider.Context context, Consumer<RenderLayer<AvatarRenderState, NpcPlayerModel>> sink) {
        for (Factory factory : FACTORIES) {
            try {
                RenderLayer<AvatarRenderState, NpcPlayerModel> layer = factory.create(renderer, context);
                if (layer != null) {
                    sink.accept(layer);
                }
            } catch (RuntimeException | LinkageError e) {
                FACTORIES.remove(factory);
            }
        }
    }

    static void extract(NpcBodyRenderer renderer, TalkboxNpcEntity entity, AvatarRenderState state) {
        for (Extractor extractor : EXTRACTORS) {
            try {
                extractor.extract(renderer, entity, state);
            } catch (RuntimeException | LinkageError e) {
                EXTRACTORS.remove(extractor);
            }
        }
    }
}
