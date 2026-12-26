package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.core.net.message.RequestHandIn;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.ability.MagicSystem;
import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.PetSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.core.team.Teams;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.craisinlord.talkbox.mc.server.PlayerItems;
import de.rubixdev.inventorio.api.InventorioAPI;
import de.rubixdev.inventorio.player.PlayerInventoryAddon;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import top.theillusivec4.curios.api.CuriosApi;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class AbilitySmokeTests {
    private static final String ARENA = "smoke";
    private static final int ARENA_SIZE = 12;
    private static final List<String> INTEGRATIONS = List.of(
            AbilityIntegrations.ICE_AND_FIRE, AbilityIntegrations.IRONS_SPELLBOOKS, AbilityIntegrations.ARS_NOUVEAU,
            AbilityIntegrations.BETTER_COMBAT, AbilityIntegrations.CREATE, AbilityIntegrations.AERONAUTICS, AbilityIntegrations.FAMILIARS,
            AbilityIntegrations.WAYSTONES, AbilityIntegrations.CURIOS, AbilityIntegrations.ANIMATIONS, AbilityIntegrations.EMBERS_ATLAS,
            AbilityIntegrations.TEAMS_AND_CLAIMS, AbilityIntegrations.CARRY_ON, AbilityIntegrations.PATCHOULI, AbilityIntegrations.BACKPACKS,
            AbilityIntegrations.INVENTORIO, AbilityIntegrations.APOTHEOSIS, AbilityIntegrations.GUARD_VILLAGERS, AbilityIntegrations.COMBAT_ROLL,
            AbilityIntegrations.FIGHT_CLUB);

    private AbilitySmokeTests() {}

    @GameTest(template = ARENA)
    public static void everyIntegrationIsActive(GameTestHelper helper) {
        List<String> inactive = new ArrayList<>();
        for (String id : INTEGRATIONS) {
            if (!Integrations.GLOBAL.isActive(id)) {
                inactive.add(id);
            }
        }
        helper.assertTrue(inactive.isEmpty(), "Integrations not active: " + inactive);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void apotheosisWorldTierStartsAtHaven(GameTestHelper helper) {
        withPlayer(helper, player -> {
            int tier = AbilityQueries.GLOBAL.worldTier(player.getUUID());
            helper.assertTrue(tier == 1, "Expected world tier 1 (haven), got " + tier);
        });
    }

    @GameTest(template = ARENA)
    public static void arsGlyphsAreTaughtAndManaIsRead(GameTestHelper helper) {
        withPlayer(helper, player -> {
            TbId glyph = TbId.of("ars_nouveau", "glyph_amplify");
            AbilityQueries.GLOBAL.teach(MagicSystem.ARS, player.getUUID(), glyph);
            helper.assertTrue(AbilityQueries.GLOBAL.knows(MagicSystem.ARS, player.getUUID(), glyph), "Amplify was not unlocked");
            double mana = AbilityQueries.GLOBAL.maxMana(MagicSystem.ARS, player.getUUID());
            helper.assertTrue(mana > 0, "Ars max mana was " + mana);
        });
    }

    @GameTest(template = ARENA)
    public static void ironsSpellsAreLearnedAndManaIsRead(GameTestHelper helper) {
        withPlayer(helper, player -> {
            TbId spell = TbId.of("irons_spellbooks", "eldritch_blast");
            helper.assertFalse(AbilityQueries.GLOBAL.knows(MagicSystem.IRONS, player.getUUID(), spell), "A new player already knows eldritch blast");
            AbilityQueries.GLOBAL.teach(MagicSystem.IRONS, player.getUUID(), spell);
            helper.assertTrue(AbilityQueries.GLOBAL.knows(MagicSystem.IRONS, player.getUUID(), spell), "Eldritch blast was not learned");
            double mana = AbilityQueries.GLOBAL.maxMana(MagicSystem.IRONS, player.getUUID());
            helper.assertTrue(mana > 0, "Iron's max mana was " + mana);
        });
    }

    @GameTest(template = ARENA)
    public static void spellsAreCastByBothMods(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(2.5, 2, 2.5));
        Zombie target = still(helper, EntityType.ZOMBIE, new Vec3(8.5, 2, 8.5));
        SpellCast fireball = new SpellCast(SpellCast.System.IRONS, TbId.of("irons_spellbooks", "firebolt"), List.of(), 1);
        SpellCast projectile = new SpellCast(SpellCast.System.ARS, null,
                List.of(TbId.of("ars_nouveau", "glyph_projectile"), TbId.of("ars_nouveau", "glyph_harm")), 1);
        boolean irons = AbilityHooks.caster(SpellCast.System.IRONS).orElseThrow().cast(npc, fireball, target, target.getEyePosition(), false);
        boolean ars = AbilityHooks.caster(SpellCast.System.ARS).orElseThrow().cast(npc, projectile, target, target.getEyePosition(), false);
        helper.assertTrue(irons, "Iron's firebolt was not cast");
        helper.assertTrue(ars, "Ars projectile harm was not cast");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void betterCombatKnowsSwordReach(GameTestHelper helper) {
        TalkboxNpcEntity npc = npc(helper, new Vec3(2.5, 2, 2.5));
        double reach = AbilityHooks.melee().orElseThrow().reach(npc, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(reach > 2, "Better Combat reach for an iron sword was " + reach);
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void npcsRideDragonsAndKeepPets(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("iceandfire", "fire_dragon"))), "The dragon mount was refused");
        npc.companion().setSpec(PetSpec.of(TbId.of("minecraft", "wolf")));
        helper.succeedWhen(() -> {
            Entity mount = npc.getVehicle();
            helper.assertTrue(mount != null && mount.getTags().contains(AbilityTags.MOUNT), "The NPC is not riding its mount");
            helper.assertTrue(AbilityHooks.flightFor(mount).isPresent(), "Ice and Fire does not fly " + mount);
            helper.assertTrue(npc.companion().pet().isPresent(), "The pet did not spawn");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void stuckRidersComeBackToTheirLeader(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("minecraft", "phantom"))), "The phantom mount was refused");
        Mob mount = npc.riding().mountEntity();
        mount.setNoAi(true);
        Mob leader = still(helper, EntityType.HUSK, new Vec3(5.5, 42, 5.5));
        leader.setNoGravity(true);
        TalkboxNpcEntity second = npc(helper, new Vec3(8.5, 2, 8.5));
        helper.assertTrue(AbilityStage.mount(second, MountSpec.of(TbId.of("minecraft", "phantom"))), "The second phantom mount was refused");
        Mob other = second.riding().mountEntity();
        other.setNoAi(true);
        Vec3 start = mount.position();
        helper.onEachTick(() -> {
            npc.riding().bringBack(null, leader);
            second.riding().bringBack(null, leader);
        });
        helper.runAfterDelay(60, () -> helper.assertTrue(mount.distanceTo(leader) > 30, "The rider was brought back before it was stuck"));
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(mount.distanceTo(leader) < 12, "The stuck rider stayed at " + mount.position() + " from " + start);
            helper.assertTrue(npc.getVehicle() == mount, "The rider lost its mount on the way back");
            helper.assertTrue(helper.getLevel().noCollision(mount), "The rider came back inside a block");
            helper.assertTrue(other.distanceTo(leader) < 12, "The second stuck rider stayed behind");
            helper.assertFalse(other.getBoundingBox().intersects(mount.getBoundingBox()), "Both riders came back to the same place");
            npc.riding().remove();
            npc.discard();
            second.riding().remove();
            second.discard();
            leader.discard();
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 60)
    public static void npcsSitOnCreateSeats(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(new BlockPos(6, 2, 6), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "white_seat")));
        TalkboxNpcEntity npc = npc(helper, new Vec3(4.5, 2, 4.5));
        boolean boarded = AbilityStage.board(npc, helper.absoluteVec(new Vec3(6.5, 2, 6.5)), 6);
        helper.assertTrue(boarded, "No seat was found");
        helper.succeedWhen(() -> helper.assertTrue(npc.isPassenger(), "The NPC is not seated"));
    }

    @GameTest(template = ARENA)
    public static void curiosGoOnNpcsAndPlayers(GameTestHelper helper) {
        withPlayer(helper, player -> {
            TalkboxNpcEntity npc = npc(helper, new Vec3(2.5, 2, 2.5));
            AbilityHooks.curios().orElseThrow().equip(npc,
                    List.of(new CurioSpec("ring",
                            ItemStackSpec.of(TbId.of("minecraft", "gold_nugget"), 1))),
                    spec -> new ItemStack(Items.GOLD_NUGGET));
            helper.assertTrue(CuriosApi.getCuriosInventory(npc)
                    .map(inventory -> inventory.isEquipped(Items.GOLD_NUGGET)).orElse(false), "The NPC is not wearing its ring");
            helper.assertFalse(AbilityQueries.GLOBAL.wearsCurio(player.getUUID(), TbId.of("minecraft", "gold_nugget"), null),
                    "A new player already wears a gold nugget");
        });
    }

    @GameTest(template = ARENA)
    public static void backpackAndInventorioItemsCount(GameTestHelper helper) {
        withPlayer(helper, player -> {
            ItemStack backpack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", "backpack")));
            BackpackWrapper.fromStack(backpack).getInventoryHandler().insertItem(0, new ItemStack(Items.DIAMOND, 5), false);
            player.getInventory().add(backpack.copy());
            helper.assertTrue(PlayerItems.count(player, stack -> stack.is(Items.DIAMOND)) == 5, "Diamonds in a carried backpack were not counted");
            player.getInventory().add(new ItemStack(Items.DIAMOND, 4));
            int stored = PlayerItems.countStored(player, stack -> stack.is(Items.DIAMOND));
            helper.assertTrue(stored == 5, "Expected 5 diamonds outside the inventory, found " + stored);
            helper.assertTrue(PlayerItems.take(player, stack -> stack.is(Items.DIAMOND), 4) == 4, "Diamonds were not taken from the inventory");
            helper.assertTrue(PlayerItems.countStored(player, stack -> stack.is(Items.DIAMOND)) == 5, "The backpack was used before the inventory");
            helper.assertTrue(storedAfterSending(stored) == stored, "The hand-in window was not told about the backpack");
            PlayerInventoryAddon addon = InventorioAPI.getInventoryAddon(player);
            helper.assertTrue(addon != null, "Inventorio has no addon for the player");
            addon.utilityBelt.set(0, new ItemStack(Items.TORCH, 3));
            helper.assertTrue(PlayerItems.count(player, stack -> stack.is(Items.TORCH)) == 3, "Torches on the utility belt were not counted");
            helper.assertTrue(PlayerItems.take(player, stack -> stack.is(Items.DIAMOND), 2) == 2, "Diamonds were not taken from the backpack");
            helper.assertTrue(PlayerItems.count(player, stack -> stack.is(Items.DIAMOND)) == 3, "The backpack still holds 5 diamonds");
        });
    }

    @GameTest(template = ARENA)
    public static void guardsSpareFriendsAndDefendThem(GameTestHelper helper) {
        floor(helper);
        Mob guard = (Mob) helper.spawn(type("guardvillagers", "guard"), new Vec3(2.5, 2, 2.5));
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        npc.setInvulnerable(false);
        Zombie zombie = still(helper, EntityType.ZOMBIE, new Vec3(8.5, 2, 8.5));
        guard.setTarget(npc);
        helper.assertTrue(guard.getTarget() == null, "The guard targeted a friendly NPC");
        npc.hurt(npc.damageSources().mobAttack(zombie), 1);
        helper.assertTrue(guard.getTarget() == zombie, "The guard did not go after the zombie that hit the NPC");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void fightingNpcsRollOutOfTheWay(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        npc.setInvulnerable(false);
        npc.combat().engage(CombatOrders.standing(CombatSpec.of(CombatRole.MELEE)));
        Zombie zombie = still(helper, EntityType.ZOMBIE, new Vec3(8.5, 2, 8.5));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(npc.onGround(), "The NPC never landed");
            boolean rolled = false;
            for (int hit = 0; hit < 60 && !rolled; hit++) {
                npc.invulnerableTime = 0;
                npc.setHealth(npc.getMaxHealth());
                rolled = !npc.hurt(npc.damageSources().mobAttack(zombie), 1);
            }
            helper.assertTrue(rolled, "The NPC never rolled in 60 hits");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void busyNpcsAreNeverThrottled(GameTestHelper helper) {
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        npc.keepTicking();
        helper.assertFalse(npc.noCulling, "An idle NPC is exempt from tick optimizers");
        npc.combat().engage(CombatOrders.standing(CombatSpec.of(CombatRole.MELEE)));
        helper.assertTrue(npc.noCulling, "A fighting NPC can be throttled");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void smallerIntegrationsAnswer(GameTestHelper helper) {
        withPlayer(helper, player -> {
            TagKey<EntityType<?>> blacklist = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("carryon", "entity_blacklist"));
            helper.assertTrue(TalkboxObjects.npcEntityType().is(blacklist), "Talkbox NPCs are not on Carry On's blacklist");
            helper.assertTrue(AbilityQueries.GLOBAL.activatedWaystones(player.getUUID(), null) == 0, "A new player has activated waystones");
            helper.assertTrue(AbilityHooks.waystones().orElseThrow().near(helper.getLevel(), player.position(), 32).isEmpty(),
                    "A waystone was found in an empty arena");
            helper.assertTrue(Teams.GLOBAL.teamOf(player.getUUID()).isEmpty(), "A new player is already in a party");
            helper.assertTrue(AbilityQueries.GLOBAL.openBook(player.getUUID(), TbId.of("patchouli", "smoke"), null, 0), "Patchouli did not open a book");
        });
    }

    private static int storedAfterSending(int stored) {
        RequestHandIn sent = new RequestHandIn(UUID.randomUUID(), 1, "", List.of(new RequestHandIn.Item(TbId.of("minecraft", "diamond"), false, 5, stored)),
                null, null, null, null, List.of());
        ByteWriter out = new ByteWriter();
        sent.write(out);
        try {
            return RequestHandIn.read(new ByteReader(out.toByteArray())).items().get(0).stored();
        } catch (MalformedMessageException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> body) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "smoke-player"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        player.moveTo(at.x, at.y, at.z, 0f, 0f);
        try {
            body.accept(player);
        } finally {
            player.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static TalkboxNpcEntity npc(GameTestHelper helper, Vec3 at) {
        return helper.spawn(TalkboxObjects.npcEntityType(), at);
    }

    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawn(type, at);
        mob.setNoAi(true);
        return mob;
    }

    private static EntityType<?> type(String namespace, String path) {
        return BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
}
