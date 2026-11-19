package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.npc.model.ModelAnimations;
import com.craisinlord.talkbox.core.npc.model.ModelGesturePlayer;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import java.io.FileNotFoundException;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.model.GeoModel;

final class GeckoNpcModel extends GeoModel<GeckoNpc> {
    final NpcModelDefinition definition;
    final BakedAnimations baked;
    final ModelAnimations animations;
    private final BakedGeoModel geometry;
    private final ResourceLocation texture;

    GeckoNpcModel(NpcModelDefinition definition, BakedGeoModel geometry, BakedAnimations baked) {
        this.definition = definition;
        this.geometry = geometry;
        this.baked = baked;
        this.texture = McIds.toMc(definition.texture());
        this.animations = new ModelAnimations(definition, baked.animations().keySet());
        getAnimationProcessor().setActiveModel(geometry);
    }

    static GeckoNpcModel load(NpcModelDefinition definition) throws FileNotFoundException {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        ResourceLocation geometry = McIds.toMc(definition.geometry());
        ResourceLocation animations = McIds.toMc(definition.animationFile());
        if (resources.getResource(geometry).isEmpty()) {
            throw new FileNotFoundException(geometry.toString());
        }
        boolean animated = resources.getResource(animations).isPresent();
        if (!animated && definition.animationFileNamed()) {
            throw new FileNotFoundException(animations.toString());
        }
        BakedGeoModel model = BakedModelFactory.getForNamespace(geometry.getNamespace())
                .constructGeoModel(GeometryTree.fromModel(FileLoader.loadModelFile(geometry, resources)));
        BakedAnimations baked = animated ? FileLoader.loadAnimationsFile(animations, resources) : new BakedAnimations(Map.of());
        return new GeckoNpcModel(definition, model, baked);
    }

    Optional<ModelGesturePlayer.Clip> clip(String name) {
        Animation animation = baked.getAnimation(name);
        return animation == null ? Optional.empty()
                : Optional.of(new ModelGesturePlayer.Clip(name, animation.loopType() == Animation.LoopType.LOOP,
                        Math.round(animation.length() * NpcModelDefinition.MILLIS_PER_TICK)));
    }

    @Override
    public BakedGeoModel getBakedModel(ResourceLocation location) {
        return geometry;
    }

    @Override
    public Animation getAnimation(GeckoNpc animatable, String name) {
        return baked.getAnimation(name);
    }

    @Override
    public void handleAnimations(GeckoNpc animatable, long instanceId, AnimationState<GeckoNpc> state, float partialTick) {
        state.setData(DataTickets.TICK, animatable.playback.ticks());
        super.handleAnimations(animatable, instanceId, state, partialTick);
    }

    @Override
    public ResourceLocation getModelResource(GeckoNpc animatable) {
        return McIds.toMc(definition.geometry());
    }

    @Override
    public ResourceLocation getTextureResource(GeckoNpc animatable) {
        return texture;
    }

    @Override
    public ResourceLocation getAnimationResource(GeckoNpc animatable) {
        return McIds.toMc(definition.animationFile());
    }
}
