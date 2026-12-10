package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.PetSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class ForgeAbilityTests {
    private static final String ARENA = "smoke";
    private static final int ARENA_SIZE = 12;
    private static final List<String> ABILITIES = List.of(
            AbilityIntegrations.ICE_AND_FIRE, AbilityIntegrations.IRONS_SPELLBOOKS, AbilityIntegrations.ARS_NOUVEAU,
            AbilityIntegrations.BETTER_COMBAT, AbilityIntegrations.CREATE, AbilityIntegrations.FAMILIARS, AbilityIntegrations.WAYSTONES,
            AbilityIntegrations.CURIOS, AbilityIntegrations.ANIMATIONS, AbilityIntegrations.EMBERS_ATLAS, AbilityIntegrations.TEAMS,
            AbilityIntegrations.CARRY_ON, AbilityIntegrations.PATCHOULI, AbilityIntegrations.BACKPACKS, AbilityIntegrations.INVENTORIO,
            AbilityIntegrations.GUARD_VILLAGERS, AbilityIntegrations.COMBAT_ROLL);

    private ForgeAbilityTests() {}

    @GameTest(template = ARENA)
    public static void noIntegrationLoadsWithoutItsMod(GameTestHelper helper) {
        List<String> active = ABILITIES.stream().filter(Integrations.GLOBAL::isActive).toList();
        helper.assertTrue(active.isEmpty(), "Integrations active without their mods: " + active);
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 60)
    public static void npcsRideTamedHorses(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("minecraft", "horse"))), "The horse mount was refused");
        helper.succeedWhen(() -> {
            Entity mount = npc.getVehicle();
            helper.assertTrue(mount instanceof Horse, "The NPC is not riding a horse");
            helper.assertTrue(mount.getTags().contains(AbilityTags.MOUNT), "The horse has no mount tag");
            helper.assertTrue(mount.getTags().contains(AbilityTags.owner(npc.getUUID())), "The horse has no owner tag");
            helper.assertTrue(((Horse) mount).isTamed(), "The horse is not tamed");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 60)
    public static void dismountRemovesTheMount(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("minecraft", "horse"))), "The horse mount was refused");
        Entity mount = npc.getVehicle();
        helper.assertTrue(mount != null, "The NPC did not mount");
        helper.assertTrue(AbilityStage.dismount(npc, true), "Dismount returned false");
        helper.succeedWhen(() -> {
            helper.assertFalse(npc.isPassenger(), "The NPC is still riding");
            helper.assertTrue(mount.isRemoved(), "The mount was not removed");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void npcsFlyGenericFlyingMounts(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(2.5, 2, 2.5));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("minecraft", "parrot"))), "The parrot mount was refused");
        Entity mount = npc.getVehicle();
        helper.assertTrue(mount != null, "The NPC did not mount the parrot");
        Vec3 target = helper.absoluteVec(new Vec3(9.5, 5, 9.5));
        double start = mount.position().distanceTo(target);
        helper.assertTrue(AbilityStage.fly(npc, target, 1.0, false), "The fly order was refused");
        helper.succeedWhen(() -> helper.assertTrue(mount.position().distanceTo(target) < start - 2.0,
                "The parrot did not fly toward the target"));
    }

    @GameTest(template = ARENA, timeoutTicks = 80)
    public static void npcsKeepTamedPets(GameTestHelper helper) {
        floor(helper);
        TalkboxNpcEntity npc = npc(helper, new Vec3(5.5, 2, 5.5));
        npc.companion().setSpec(PetSpec.of(TbId.of("minecraft", "wolf")));
        helper.succeedWhen(() -> {
            Entity pet = npc.companion().pet().orElse(null);
            helper.assertTrue(pet instanceof Wolf, "The wolf pet did not spawn");
            helper.assertTrue(((Wolf) pet).isTame(), "The wolf is not tame");
            helper.assertTrue(npc.getUUID().equals(((Wolf) pet).getOwnerUUID()), "The wolf does not belong to the NPC");
            helper.assertTrue(pet.getTags().contains(AbilityTags.PET), "The wolf has no pet tag");
        });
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
}
