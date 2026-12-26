package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.iafenvoy.iceandfire.entity.EntityDragonBase;
import com.iafenvoy.iceandfire.entity.util.dragon.IafDragonDestructionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class DragonGameTests {
    private static final BlockPos TARGET = new BlockPos(4, 1, 4);
    private static final int BREATHS = 200;

    private DragonGameTests() {}

    @GameTest(template = "smoke", timeoutTicks = 200)
    public static void riddenDragonsSpareTheGround(GameTestHelper helper) {
        TalkboxNpcEntity npc = rider(helper);
        helper.startSequence()
                .thenWaitUntil(() -> dragon(helper, npc))
                .thenExecute(() -> {
                    EntityDragonBase dragon = dragon(helper, npc);
                    helper.assertTrue(dragon.isAlliedTo(npc), "The dragon would burn its own rider");
                    breathe(helper, dragon);
                    helper.assertTrue(scorched(helper) == 0, "A dragon with an NPC on it scorched " + scorched(helper) + " blocks");
                    npc.stopRiding();
                    breathe(helper, dragon);
                    helper.assertTrue(scorched(helper) > 0, "A dragon without a rider left the ground alone, so this test proves nothing");
                    dragon.discard();
                    npc.discard();
                })
                .thenSucceed();
    }

    @GameTest(template = "smoke", timeoutTicks = 200)
    public static void riddenDragonsHitInTheirOwnRhythm(GameTestHelper helper) {
        TalkboxNpcEntity npc = rider(helper);
        Mob husk = helper.spawn(EntityType.HUSK, new Vec3(6.5, 2, 6.5));
        husk.setNoAi(true);
        helper.startSequence()
                .thenWaitUntil(() -> dragon(helper, npc))
                .thenExecute(() -> {
                    DamageSource bite = husk.damageSources().mobAttack(dragon(helper, npc));
                    husk.invulnerableTime = 0;
                    helper.assertTrue(husk.hurt(bite, 1), "The dragon could not hurt the husk");
                    helper.assertTrue(husk.invulnerableTime == 0, "The dragon used up the husk's protection");
                    helper.assertFalse(husk.hurt(bite, 1), "The dragon hit twice at once");
                    helper.assertTrue(husk.hurt(husk.damageSources().generic(), 1), "The dragon cancelled another hit");
                })
                .thenIdle(11)
                .thenExecute(() -> {
                    helper.assertTrue(husk.hurt(husk.damageSources().mobAttack(dragon(helper, npc)), 1), "The dragon did not hit again");
                    dragon(helper, npc).discard();
                    npc.discard();
                })
                .thenSucceed();
    }

    private static TalkboxNpcEntity rider(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
            }
        }
        TalkboxNpcEntity npc = helper.spawn(TalkboxObjects.npcEntityType(), new Vec3(2.5, 2, 2.5));
        npc.combat().engage(CombatOrders.standing(CombatSpec.of(CombatRole.MELEE)));
        helper.assertTrue(AbilityStage.mount(npc, MountSpec.of(TbId.of("iceandfire", "fire_dragon"))), "The dragon mount was refused");
        return npc;
    }

    private static EntityDragonBase dragon(GameTestHelper helper, TalkboxNpcEntity npc) {
        helper.assertTrue(npc.getVehicle() instanceof EntityDragonBase, "The NPC is not riding its dragon");
        return (EntityDragonBase) npc.getVehicle();
    }

    private static void breathe(GameTestHelper helper, EntityDragonBase dragon) {
        for (int i = 0; i < BREATHS; i++) {
            IafDragonDestructionManager.destroyAreaBreath(helper.getLevel(), helper.absolutePos(TARGET), dragon);
        }
    }

    private static int scorched(GameTestHelper helper) {
        int scorched = 0;
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                if (!helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK) || !helper.getBlockState(new BlockPos(x, 2, z)).isAir()) {
                    scorched++;
                }
            }
        }
        return scorched;
    }
}
