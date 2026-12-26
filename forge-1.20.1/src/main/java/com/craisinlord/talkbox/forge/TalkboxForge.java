package com.craisinlord.talkbox.forge;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.compat.kubejs.TalkboxKubeJS;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.forge.client.TalkboxForgeClient;
import com.craisinlord.talkbox.mc.Slf4jTbLog;
import com.craisinlord.talkbox.mc.command.TalkboxCommands;
import com.craisinlord.talkbox.mc.content.TalkboxContentReloader;
import com.craisinlord.talkbox.mc.interact.InteractStage;
import com.craisinlord.talkbox.mc.interact.InteractionHandler;
import com.craisinlord.talkbox.mc.interact.WorldEvents;
import com.craisinlord.talkbox.mc.quest.QuestEvents;
import com.craisinlord.talkbox.mc.combat.AllyDamage;
import com.craisinlord.talkbox.mc.server.PlayerShields;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Talkbox.MOD_ID)
public final class TalkboxForge {
    private static final String KUBEJS = "kubejs";

    public TalkboxForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ForgeContent.register(modBus);
        Talkbox.init(new ForgeLoaderPlatform(ForgeContent.bindingStore()));
        Integrations.GLOBAL.load(ForgeIntegrations.ABILITIES, modId -> ModList.get().isLoaded(modId), new Slf4jTbLog(Talkbox.LOGGER));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ForgeNetwork::register));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ForgeContent::registerCriteria));
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(TalkboxForge::setupKubeJs));
        modBus.addListener((FMLLoadCompleteEvent event) -> Talkbox.freeze());
        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ForgePermissions::gather);
        bus.addListener((ServerAboutToStartEvent event) -> Talkbox.runtime().serverStarting(event.getServer()));
        bus.addListener((ServerStoppingEvent event) -> Talkbox.runtime().serverStopping(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> Talkbox.runtime().serverStopped(event.getServer()));
        bus.addListener(TalkboxForge::onServerTick);
        bus.addListener(TalkboxForge::onLevelSave);
        bus.addListener(TalkboxForge::onLogin);
        bus.addListener(TalkboxForge::onLogout);
        bus.addListener(TalkboxForge::onEntityInteract);
        bus.addListener(TalkboxForge::onEntityInteractAt);
        bus.addListener(TalkboxForge::onBlockInteract);
        bus.addListener(TalkboxForge::onItemUse);
        bus.addListener((AttackEntityEvent event) -> WorldEvents.playerAttacked(event.getEntity(), event.getTarget()));
        bus.addListener(EventPriority.HIGHEST, TalkboxForge::shieldPlayer);
        bus.addListener(TalkboxForge::onAttacked);
        bus.addListener(TalkboxForge::onItemToss);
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
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TalkboxForgeClient.init(modBus));
    }

    private static void onAttacked(LivingAttackEvent event) {
        if (AllyDamage.spares(event.getSource(), event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        WorldEvents.entityDamaged(event.getEntity(), event.getSource());
    }

    private static void shieldPlayer(LivingAttackEvent event) {
        if (PlayerShields.blocks(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    private static void onItemToss(ItemTossEvent event) {
        if (event.getEntity().getOwner() != null) {
            WorldEvents.itemTossed(event.getPlayer(), event.getEntity().getItem());
        }
    }

    private static void setupKubeJs() {
        if (Talkbox.runtime().loader().isModLoaded(KUBEJS)) {
            TalkboxKubeJS.setup();
        }
    }

    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Talkbox.runtime().tick(event.getServer());
        }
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
