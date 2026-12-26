package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.compat.kubejs.TalkboxKubeJS;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.DirectionalPayloadHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@Mod(Talkbox.MOD_ID)
public final class TalkboxNeoForge {
    private static final String CHANNEL_VERSION = "1";
    private static final String KUBEJS = "kubejs";

    public TalkboxNeoForge(IEventBus modBus) {
        NeoForgeContent.register(modBus);
        Talkbox.init(new NeoForgeLoaderPlatform(NeoForgeContent.bindingStore()));
        Integrations.GLOBAL.load(NeoForgeIntegrations.ABILITIES, modId -> ModList.get().isLoaded(modId), new Slf4jTbLog(Talkbox.LOGGER));
        modBus.addListener(TalkboxNeoForge::registerPayloads);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(TalkboxNeoForge::setupKubeJs));
        modBus.addListener((FMLLoadCompleteEvent event) -> Talkbox.freeze());
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(NeoForgePermissions::gather);
        bus.addListener((ServerAboutToStartEvent event) -> Talkbox.runtime().serverStarting(event.getServer()));
        bus.addListener((ServerStoppingEvent event) -> Talkbox.runtime().serverStopping(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> Talkbox.runtime().serverStopped(event.getServer()));
        bus.addListener((ServerTickEvent.Post event) -> Talkbox.runtime().tick(event.getServer()));
        bus.addListener(TalkboxNeoForge::onLevelSave);
        bus.addListener(TalkboxNeoForge::onLogin);
        bus.addListener(TalkboxNeoForge::onLogout);
        bus.addListener(TalkboxNeoForge::onEntityInteract);
        bus.addListener(TalkboxNeoForge::onEntityInteractAt);
        bus.addListener(TalkboxNeoForge::onBlockInteract);
        bus.addListener(TalkboxNeoForge::onItemUse);
        bus.addListener((AttackEntityEvent event) -> WorldEvents.playerAttacked(event.getEntity(), event.getTarget()));
        bus.addListener(TalkboxNeoForge::onProjectileImpact);
        bus.addListener(EventPriority.HIGHEST, TalkboxNeoForge::shieldPlayer);
        bus.addListener(TalkboxNeoForge::onIncomingDamage);
        bus.addListener(TalkboxNeoForge::onItemToss);
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> QuestEvents.killed(event.getSource().getEntity(), event.getEntity()));
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> WorldEvents.entityDied(event.getEntity(), event.getSource()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (!event.isEndConquered()) {
                WorldEvents.playerRespawned(event.getEntity());
            }
        });
        bus.addListener((PlayerEvent.ItemCraftedEvent event) -> QuestEvents.crafted(event.getEntity(), event.getCrafting(), event.getCrafting().getCount()));
        bus.addListener((AdvancementEvent.AdvancementEarnEvent event) -> QuestEvents.advancementEarned(event.getEntity(), event.getAdvancement()));
        bus.addListener((RegisterCommandsEvent event) -> TalkboxCommands.register(event.getDispatcher(), event.getBuildContext()));
        bus.addListener((AddReloadListenerEvent event) -> event.addListener(new TalkboxContentReloader()));
    }

    private static void onItemToss(ItemTossEvent event) {
        if (event.getEntity().getOwner() != null) {
            WorldEvents.itemTossed(event.getPlayer(), event.getEntity().getItem());
        }
    }

    private static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit) {
            WorldEvents.projectileHit(event.getProjectile(), hit.getEntity());
        }
    }

    private static void shieldPlayer(LivingIncomingDamageEvent event) {
        if (PlayerShields.blocks(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (WeaponEffects.spares(event.getSource(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getSource().getDirectEntity() instanceof Projectile)) {
            WorldEvents.entityDamaged(event.getEntity(), event.getSource());
        }
    }

    private static void setupKubeJs() {
        if (Talkbox.runtime().loader().isModLoaded(KUBEJS)) {
            TalkboxKubeJS.setup();
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(Talkbox.MOD_ID).versioned(CHANNEL_VERSION).playBidirectional(TalkboxPayload.TYPE, TalkboxPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(TalkboxNeoForge::onClientbound, TalkboxNeoForge::onServerbound));
    }

    private static void onClientbound(TalkboxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TalkboxNetwork.dispatchClientbound(payload.data()));
    }

    private static void onServerbound(TalkboxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                TalkboxNetwork.receiveServerbound(player, payload.data());
            }
        });
    }

    private static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            Talkbox.runtime().worldSave();
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Talkbox.runtime().playerJoin(player);
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Talkbox.runtime().playerLeave(player);
        }
    }

    private static void onEntityInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!InteractStage.handles(event.getTarget(), true)) {
            return;
        }
        InteractionResult result = InteractionHandler.onEntityInteract(event.getEntity(), event.getLevel(), event.getHand(), event.getTarget());
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!InteractStage.handles(event.getTarget(), false)) {
            return;
        }
        InteractionResult result = InteractionHandler.onEntityInteract(event.getEntity(), event.getLevel(), event.getHand(), event.getTarget());
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (InteractionHandler.onItemUse(event.getEntity(), event.getLevel(), event.getHand())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void onBlockInteract(PlayerInteractEvent.RightClickBlock event) {
        InteractionResult result = InteractionHandler.onBlockInteract(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }
}
