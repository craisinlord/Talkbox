package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.entity.ArmedVillagerRenderer;
import com.craisinlord.talkbox.client.entity.NpcBodyRenderer;
import com.craisinlord.talkbox.client.entity.NpcModelAnimations;
import com.craisinlord.talkbox.client.entity.NpcPlayerModel;
import com.craisinlord.talkbox.compat.jade.NpcJadeProvider;
import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSinks;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import dev.tysontheember.embersatlas.client.AtlasClient;
import dev.tysontheember.embersatlas.marker.MarkerStore;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.client.render.CuriosLayer;

@EventBusSubscriber(modid = "talkbox", value = Dist.CLIENT)
public final class ClientSmoke {
    private static final boolean ENABLED = Boolean.getBoolean("talkbox.clientSmoke");
    private static final String WORLD = "talkbox-smoke";
    private static final String SWING = "bettercombat:one_handed_slash_horizontal_right";
    private static final String WAYPOINT = "Talkbox smoke waypoint";
    private static final List<Item> VILLAGER_WEAPONS = List.of(Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.BOW);
    private static final List<String> VILLAGER_CLOTHES = List.of("minecraft:weaponsmith|minecraft:plains", "minecraft:weaponsmith|minecraft:plains",
            "minecraft:farmer|minecraft:desert", "minecraft:fletcher|minecraft:taiga");
    private static final int SWING_SHOTS = 6;
    private static final int SETTLE_TICKS = 60;
    private static final int RENDER_TICKS = 40;
    private static final int ANIMATION_TICKS = 12;
    private static final int TIMEOUT_TICKS = 20 * 60 * 5;
    private static final long WATCHDOG_MILLIS = 15 * 60 * 1000L;
    private static final List<String> CLIENT_INTEGRATIONS = List.of(AbilityIntegrations.CURIOS, AbilityIntegrations.ANIMATIONS,
            AbilityIntegrations.EMBERS_ATLAS, AbilityIntegrations.BACKPACKS, AbilityIntegrations.BETTER_COMBAT);

    private enum Stage { TITLE, LOADING, SETTLING, SPAWNED, ANIMATING, WAYPOINT_ADDED, WAYPOINT_CLEARED, SCREENSHOT, VILLAGERS, DONE }

    private static Stage stage = Stage.TITLE;
    private static int ticks;
    private static int totalTicks;
    private static boolean animationMoved;
    private static int frames;
    private static int lastShotFrame;
    private static int swingShots;
    private static int animationWait;
    private static TalkboxNpcEntity npc;
    private static final List<String> passed = new ArrayList<>();
    private static final List<String> failed = new ArrayList<>();

    static {
        if (ENABLED) {
            Thread watchdog = new Thread(() -> {
                try {
                    Thread.sleep(WATCHDOG_MILLIS);
                } catch (InterruptedException e) {
                    return;
                }
                System.out.println("Talkbox client smoke failed: the client did not finish within 15 minutes");
                Runtime.getRuntime().halt(1);
            }, "talkbox-client-smoke-watchdog");
            watchdog.setDaemon(true);
            watchdog.start();
        }
    }

    private ClientSmoke() {}

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        frames++;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == Stage.DONE) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ticks++;
        if (stage != Stage.TITLE && ++totalTicks > TIMEOUT_TICKS) {
            failed.add("timed out at stage " + stage);
            finish(minecraft);
            return;
        }
        try {
            advance(minecraft);
        } catch (RuntimeException | LinkageError | ReflectiveOperationException e) {
            e.printStackTrace(System.out);
            failed.add("stage " + stage + " threw " + e);
            finish(minecraft);
        }
    }

    private static void advance(Minecraft minecraft) throws ReflectiveOperationException {
        switch (stage) {
            case TITLE -> {
                if (minecraft.getOverlay() == null && minecraft.screen instanceof TitleScreen) {
                    createWorld(minecraft);
                    next(Stage.LOADING);
                }
            }
            case LOADING -> {
                if (minecraft.player != null && minecraft.level != null && minecraft.getSingleplayerServer() != null) {
                    next(Stage.SETTLING);
                }
            }
            case SETTLING -> {
                if (minecraft.screen != null) {
                    minecraft.setScreen(null);
                }
                if (ticks >= SETTLE_TICKS) {
                    checkIntegrations();
                    spawn(minecraft);
                    next(Stage.SPAWNED);
                }
            }
            case SPAWNED -> {
                if (minecraft.screen != null) {
                    minecraft.setScreen(null);
                }
                if (npc == null && minecraft.level != null) {
                    npc = minecraft.level.getEntitiesOfClass(TalkboxNpcEntity.class, minecraft.player.getBoundingBox().inflate(16)).stream()
                            .findFirst().orElse(null);
                }
                if (npc != null && ticks >= RENDER_TICKS) {
                    checkRenderLayers(minecraft);
                    checkCurios();
                    checkJade(minecraft);
                    checkAnimationSource();
                    int id = npc.getId();
                    minecraft.getSingleplayerServer().execute(() -> {
                        if (minecraft.getSingleplayerServer().overworld().getEntity(id) instanceof TalkboxNpcEntity served) {
                            served.playAnimation(SWING);
                        }
                    });
                    next(Stage.ANIMATING);
                } else if (ticks >= RENDER_TICKS * 4) {
                    failed.add("the spawned NPC never reached the client");
                    finish(minecraft);
                }
            }
            case ANIMATING -> {
                if (npc.animation().isEmpty()) {
                    ticks = 0;
                    if (++animationWait > ANIMATION_TICKS * 10) {
                        check("animations: the swing reached the client", false);
                        finish(minecraft);
                    }
                    return;
                }
                animationMoved |= animateOnce(minecraft);
                if (ticks >= ANIMATION_TICKS) {
                    check("animations: a Better Combat swing moves the NPC's arms", animationMoved);
                    check("animations: the animator stayed installed", animator() != null);
                    WaypointSinks.GLOBAL.publish(List.of(new QuestWaypointsMessage.Waypoint(TbId.of("talkbox", "smoke"), "visit", WAYPOINT,
                            null, npc.getX(), npc.getY(), npc.getZ(), true)));
                    next(Stage.WAYPOINT_ADDED);
                }
            }
            case WAYPOINT_ADDED -> {
                if (ticks >= 5) {
                    check("ember's atlas: quest waypoints become map markers", atlasHasWaypoint());
                    WaypointSinks.GLOBAL.publish(List.of());
                    next(Stage.WAYPOINT_CLEARED);
                }
            }
            case WAYPOINT_CLEARED -> {
                if (ticks >= 5) {
                    check("ember's atlas: finished waypoints are removed", !atlasHasWaypoint());
                    next(Stage.SCREENSHOT);
                }
            }
            case SCREENSHOT -> {
                if (ticks == 2) {
                    Screenshot.grab(minecraft.gameDirectory, "talkbox-client-smoke.png", minecraft.getMainRenderTarget(),
                            message -> System.out.println("Talkbox client smoke screenshot: " + message.getString()));
                }
                if (ticks >= 10) {
                    spawnVillagers(minecraft);
                    next(Stage.VILLAGERS);
                }
            }
            case VILLAGERS -> {
                minecraft.options.hideGui = true;
                if (ticks == RENDER_TICKS) {
                    List<TalkboxNpcEntity> villagers = villagers(minecraft);
                    check("villagers: all four reached the client", villagers.size() == VILLAGER_WEAPONS.size());
                    check("villagers: only the fighters uncross their arms", villagers.stream().filter(villager -> ArmedVillagerRenderer.fits(villager,
                            TalkboxClient.state().disguises().dummyFor(villager))).count() == VILLAGER_WEAPONS.size() - 1);
                    grab(minecraft, "villagers-ready");
                    swingVillagers(minecraft);
                }
                if (ticks > RENDER_TICKS && swingShots < SWING_SHOTS && frames > lastShotFrame
                        && villagers(minecraft).stream().anyMatch(villager -> !villager.animation().isEmpty())) {
                    lastShotFrame = frames;
                    grab(minecraft, "villagers-swing-" + ++swingShots);
                }
                if (ticks == RENDER_TICKS * 3) {
                    check("villagers: the swing was drawn over several frames", swingShots == SWING_SHOTS);
                    check("villagers: drawing them did not fail", villagers(minecraft).stream()
                            .allMatch(villager -> TalkboxClient.state().disguises().dummyFor(villager) != null));
                }
                if (ticks >= RENDER_TICKS * 3 + 10) {
                    finish(minecraft);
                }
            }
            default -> {
            }
        }
    }

    private static void next(Stage following) {
        stage = following;
        ticks = 0;
    }

    private static void createWorld(Minecraft minecraft) {
        Path saves = minecraft.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        if (Files.exists(saves)) {
            try (Stream<Path> walk = Files.walk(saves)) {
                for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not clear the old smoke world", e);
            }
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(),
                new TitleScreen());
    }

    private static void checkIntegrations() {
        for (String id : CLIENT_INTEGRATIONS) {
            check("integration " + id + " is active", Integrations.GLOBAL.isActive(id));
        }
    }

    private static void spawn(Minecraft minecraft) {
        ServerPlayer player = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
        minecraft.getSingleplayerServer().execute(() -> {
            ServerLevel level = player.serverLevel();
            Vec3 feet = player.position();
            player.teleportTo(level, feet.x, feet.y, feet.z, 0f, 10f);
            TalkboxNpcEntity spawned = TalkboxObjects.npcEntityType().create(level);
            spawned.moveTo(feet.x, feet.y, feet.z + 3, 180f, 0f);
            spawned.setYHeadRot(180f);
            spawned.setYBodyRot(180f);
            spawned.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            level.addFreshEntity(spawned);
            ItemStack backpack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", "gold_backpack")));
            AbilityHooks.curios().orElseThrow().equip(spawned,
                    List.of(new CurioSpec("ring", ItemStackSpec.of(TbId.of("minecraft", "gold_nugget"), 1)),
                            new CurioSpec("back", ItemStackSpec.of(TbId.of("sophisticatedbackpacks", "gold_backpack"), 1))),
                    spec -> spec.slot().equals("back") ? backpack.copy() : new ItemStack(Items.GOLD_NUGGET));
        });
    }

    private static List<TalkboxNpcEntity> villagers(Minecraft minecraft) {
        return minecraft.level.getEntitiesOfClass(TalkboxNpcEntity.class, minecraft.player.getBoundingBox().inflate(16)).stream()
                .filter(entity -> entity.villagerDress() != null).toList();
    }

    private static void grab(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, "talkbox-" + name + ".png", minecraft.getMainRenderTarget(),
                message -> System.out.println("Talkbox client smoke screenshot: " + message.getString()));
    }

    private static void eachServedVillager(Minecraft minecraft, Consumer<TalkboxNpcEntity> action) {
        List<Integer> ids = villagers(minecraft).stream().map(TalkboxNpcEntity::getId).toList();
        minecraft.getSingleplayerServer().execute(() -> ids.forEach(id -> {
            if (minecraft.getSingleplayerServer().overworld().getEntity(id) instanceof TalkboxNpcEntity served) {
                action.accept(served);
            }
        }));
    }

    private static void swingVillagers(Minecraft minecraft) {
        eachServedVillager(minecraft, served -> {
            if (served.isAggressive() && !served.getMainHandItem().is(Items.BOW)) {
                served.playAnimation(served.getMainHandItem().is(Items.DIAMOND_AXE) ? "bettercombat:two_handed_slam" : SWING);
            }
        });
    }

    private static void spawnVillagers(Minecraft minecraft) {
        ServerPlayer player = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
        int old = npc.getId();
        minecraft.getSingleplayerServer().execute(() -> {
            ServerLevel level = player.serverLevel();
            level.getEntity(old).discard();
            for (int i = 0; i < VILLAGER_WEAPONS.size(); i++) {
                TalkboxNpcEntity spawned = TalkboxObjects.npcEntityType().create(level);
                spawned.moveTo(player.getX() + 1.95 - i * 1.3, player.getY(), player.getZ() + 2.6, 180f, 0f);
                spawned.setYHeadRot(180f);
                spawned.setYBodyRot(180f);
                spawned.setDisguise("minecraft:villager#" + VILLAGER_CLOTHES.get(i) + "|");
                spawned.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VILLAGER_WEAPONS.get(i)));
                spawned.setAggressive(i > 0);
                level.addFreshEntity(spawned);
            }
        });
    }

    private static void checkRenderLayers(Minecraft minecraft) throws ReflectiveOperationException {
        EntityRenderer<? super TalkboxNpcEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(npc);
        List<NpcBodyRenderer> bodies = new ArrayList<>();
        for (Field field : renderer.getClass().getDeclaredFields()) {
            if (field.getType() == NpcBodyRenderer.class) {
                field.setAccessible(true);
                bodies.add((NpcBodyRenderer) field.get(renderer));
            }
        }
        check("curios: both NPC body renderers were found", bodies.size() == 2);
        Field layers = LivingEntityRenderer.class.getDeclaredField("layers");
        layers.setAccessible(true);
        for (NpcBodyRenderer body : bodies) {
            List<?> list = (List<?>) layers.get(body);
            check("curios: the NPC body renderer draws curios", list.stream().anyMatch(layer -> layer instanceof CuriosLayer<?, ?>));
            check("curios: render layers are real layers", list.stream().allMatch(layer -> layer instanceof RenderLayer<?, ?>));
        }
    }

    private static void checkCurios() {
        boolean ring = CuriosApi.getCuriosInventory(npc).map(inventory -> inventory.isEquipped(Items.GOLD_NUGGET)).orElse(false);
        boolean backpack = CuriosApi.getCuriosInventory(npc)
                .map(inventory -> inventory.isEquipped(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("sophisticatedbackpacks")))
                .orElse(false);
        check("curios: the NPC's ring reached the client", ring);
        check("backpacks: the NPC's backpack reached the client", backpack);
    }

    private static void checkJade(Minecraft minecraft) {
        List<?> providers = snownee.jade.impl.WailaClientRegistration.instance().getEntityProviders(npc, provider -> true);
        check("jade: the NPC tooltip provider is registered", providers.contains(NpcJadeProvider.INSTANCE));
        snownee.jade.impl.ui.BoxElement root = snownee.jade.overlay.WailaTickHandler.instance().rootElement;
        check("jade: looking at the NPC shows a tooltip", root != null && minecraft.crosshairPickEntity == npc);
    }

    private static void checkAnimationSource() {
        check("animations: Better Combat's swing animation is loaded",
                PlayerAnimationRegistry.getAnimationOptional(ResourceLocation.parse(SWING)).isPresent());
        Object current = animator();
        check("animations: Talkbox's animator is installed", current != null && current.getClass().getName().endsWith("NpcAnimator"));
    }

    private static boolean animateOnce(Minecraft minecraft) throws ReflectiveOperationException {
        EntityRenderer<? super TalkboxNpcEntity> renderer = minecraft.getEntityRenderDispatcher().getRenderer(npc);
        for (Field field : renderer.getClass().getDeclaredFields()) {
            if (field.getType() == NpcBodyRenderer.class) {
                field.setAccessible(true);
                NpcPlayerModel model = ((NpcBodyRenderer) field.get(renderer)).getModel();
                model.rightArm.resetPose();
                model.leftArm.resetPose();
                model.body.resetPose();
                Method animate = NpcModelAnimations.class.getDeclaredMethod("animate", TalkboxNpcEntity.class, NpcPlayerModel.class, float.class);
                animate.setAccessible(true);
                animate.invoke(null, npc, model, 0.5f);
                if (moved(model.rightArm) || moved(model.leftArm) || moved(model.body)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean moved(ModelPart part) {
        var initial = part.getInitialPose();
        return Math.abs(part.xRot - initial.xRot) > 1.0e-3f || Math.abs(part.yRot - initial.yRot) > 1.0e-3f
                || Math.abs(part.zRot - initial.zRot) > 1.0e-3f;
    }

    private static Object animator() {
        try {
            Field field = NpcModelAnimations.class.getDeclaredField("animator");
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean atlasHasWaypoint() {
        MarkerStore store = AtlasClient.markers();
        return store != null && store.all().stream().anyMatch(marker -> "Talkbox".equals(marker.group) && WAYPOINT.equals(marker.name));
    }

    private static void check(String name, boolean ok) {
        (ok ? passed : failed).add(name);
        System.out.println("Talkbox client smoke " + (ok ? "pass" : "FAIL") + ": " + name);
    }

    private static void finish(Minecraft minecraft) {
        stage = Stage.DONE;
        if (failed.isEmpty()) {
            System.out.println("Talkbox client smoke: " + passed.size() + " checks passed");
        } else {
            System.out.println("Talkbox client smoke: " + failed.size() + " checks failed");
            failed.forEach(name -> System.out.println("  - " + name));
        }
        minecraft.stop();
    }
}
