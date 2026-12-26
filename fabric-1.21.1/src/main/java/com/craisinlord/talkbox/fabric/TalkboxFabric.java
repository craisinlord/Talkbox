package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.mc.Slf4jTbLog;
import com.craisinlord.talkbox.mc.command.TalkboxCommands;
import com.craisinlord.talkbox.mc.content.TalkboxContentReloader;
import com.craisinlord.talkbox.mc.interact.InteractStage;
import com.craisinlord.talkbox.mc.interact.InteractionHandler;
import com.craisinlord.talkbox.mc.interact.WorldEvents;
import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.quest.QuestEvents;
import com.craisinlord.talkbox.mc.server.PlayerShields;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;

public final class TalkboxFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricContent content = FabricContent.register();
        Talkbox.init(new FabricLoaderPlatform(new FabricBindingStore(content.bindingAttachment())));
        Integrations.GLOBAL.load(FabricIntegrations.ABILITIES, modId -> FabricLoader.getInstance().isModLoaded(modId), new Slf4jTbLog(Talkbox.LOGGER));
        registerNetworking();
        registerEvents();
        registerReloadListener();
    }

    private static void registerNetworking() {
        PayloadTypeRegistry.playS2C().register(TalkboxPayload.TYPE, TalkboxPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(TalkboxPayload.TYPE, TalkboxPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TalkboxPayload.TYPE,
                (payload, context) -> TalkboxNetwork.receiveServerbound(context.player(), payload.data()));
    }

    private static void registerEvents() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> Talkbox.runtime().serverStarting(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> Talkbox.runtime().serverStopping(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Talkbox.runtime().serverStopped(server));
        ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> Talkbox.runtime().worldSave());
        ServerTickEvents.END_SERVER_TICK.register(server -> Talkbox.runtime().tick(server));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Talkbox.runtime().playerJoin(handler.player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> InteractStage.handles(entity, hit != null)
                ? InteractionHandler.onEntityInteract(player, level, hand, entity)
                : InteractionResult.PASS);
        UseBlockCallback.EVENT.register(InteractionHandler::onBlockInteract);
        UseItemCallback.EVENT.register((player, level, hand) -> InteractionHandler.onItemUse(player, level, hand)
                ? InteractionResultHolder.success(player.getItemInHand(hand))
                : InteractionResultHolder.pass(player.getItemInHand(hand)));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide()) {
                WorldEvents.playerAttacked(player, entity);
            }
            return InteractionResult.PASS;
        });
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, killer, victim) -> QuestEvents.killed(killer, victim));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !PlayerShields.blocks(entity, source) && !WeaponEffects.spares(source, entity));
        ServerLivingEntityEvents.AFTER_DEATH.register(WorldEvents::entityDied);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) {
                WorldEvents.playerRespawned(newPlayer);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) ->
                TalkboxCommands.register(dispatcher, buildContext));
    }

    private static void registerReloadListener() {
        TalkboxContentReloader delegate = new TalkboxContentReloader();
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new IdentifiableResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return TalkboxContentReloader.listenerId();
            }

            @Override
            public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                    ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler, Executor prepareExecutor, Executor applyExecutor) {
                return delegate.reload(barrier, manager, prepareProfiler, applyProfiler, prepareExecutor, applyExecutor);
            }
        });
    }
}
