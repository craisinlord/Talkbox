package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.npc.model.ModelAnimations;
import com.craisinlord.talkbox.core.npc.model.ModelGesturePlayer;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.geckolib.animation.object.LoopType;
import com.geckolib.cache.animation.Animation;
import com.geckolib.cache.animation.BakedAnimations;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.loading.loader.GeckoLibGsonLoader;
import com.geckolib.loading.math.MathParser;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import java.io.FileNotFoundException;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

final class GeckoNpcModel extends GeoModel<GeckoNpc> {
    private static final double MILLIS_PER_SECOND = 1000.0;

    final NpcModelDefinition definition;
    final BakedAnimations baked;
    final ModelAnimations animations;
    private final BakedGeoModel geometry;
    private final Identifier texture;

    GeckoNpcModel(NpcModelDefinition definition, BakedGeoModel geometry, BakedAnimations baked) {
        this.definition = definition;
        this.geometry = geometry;
        this.baked = baked;
        this.texture = McIds.toMc(definition.texture());
        this.animations = new ModelAnimations(definition, baked.animations().keySet());
    }

    static GeckoNpcModel load(NpcModelDefinition definition) throws FileNotFoundException {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        GeckoLibGsonLoader loader = new GeckoLibGsonLoader();
        Identifier geometry = McIds.toMc(definition.geometry());
        Identifier animations = McIds.toMc(definition.animationFile());
        Optional<Resource> geometryFile = resources.getResource(geometry);
        if (geometryFile.isEmpty()) {
            throw new FileNotFoundException(geometry.toString());
        }
        Optional<Resource> animationFile = resources.getResource(animations);
        if (animationFile.isEmpty() && definition.animationFileNamed()) {
            throw new FileNotFoundException(animations.toString());
        }
        BakedGeoModel model = loader.bakeGeckoLibModelFile(geometry, loader.deserializeGeckoLibModelFile(geometry, geometryFile.get()));
        BakedAnimations baked = animationFile.isEmpty() ? new BakedAnimations(Map.of())
                : loader.bakeGeckoLibAnimationsFile(animations, loader.deserializeGeckoLibAnimationFile(animations, animationFile.get()),
                        MathParser.createWithDeduplication());
        return new GeckoNpcModel(definition, model, baked);
    }

    Optional<ModelGesturePlayer.Clip> clip(String name) {
        Animation animation = baked.getAnimation(name);
        return animation == null ? Optional.empty()
                : Optional.of(new ModelGesturePlayer.Clip(name, animation.loopType() == LoopType.LOOP, Math.round(animation.length() * MILLIS_PER_SECOND)));
    }

    @Override
    public BakedGeoModel getBakedModel(Identifier location) {
        return geometry;
    }

    @Override
    public Animation getBakedAnimation(GeckoNpc animatable, String name) {
        return baked.getAnimation(name);
    }

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return McIds.toMc(definition.geometry());
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return texture;
    }

    @Override
    public Identifier getAnimationResource(GeckoNpc animatable) {
        return McIds.toMc(definition.animationFile());
    }
}
