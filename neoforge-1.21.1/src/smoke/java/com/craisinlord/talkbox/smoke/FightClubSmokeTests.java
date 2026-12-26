package com.craisinlord.talkbox.smoke;

import com.craisinlord.fightclub.combat.DaggerProjectile;
import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class FightClubSmokeTests {
    private static final String ARENA = "smoke";
    private static final float DAMAGE = 4;

    private FightClubSmokeTests() {}

    @GameTest(template = ARENA)
    public static void longswordsSpinIntoCrowdsButSpareAllies(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "fight_club:iron_longsword");
        Mob front = husk(helper, new Vec3(5.5, 2, 7.2));
        Mob back = husk(helper, new Vec3(5.5, 2, 3.8));
        TalkboxNpcEntity friend = fighter(helper, "minecraft:air", new Vec3(7.2, 2, 5.5));
        LivingEntity villager = still(helper, EntityType.VILLAGER, new Vec3(3.8, 2, 5.5));
        AbilityHooks.Moves moves = AbilityHooks.moves().orElseThrow();
        ItemStack weapon = npc.getMainHandItem();
        helper.assertTrue(moves.open(npc, weapon, front, DAMAGE, npc.combat()::strikes), "The NPC did not spin at two enemies");
        helper.assertTrue(hurt(front) && hurt(back), "The spin missed an enemy");
        helper.assertTrue(!hurt(friend) && !hurt(villager), "The spin hurt a friend");
        helper.assertTrue(!moves.open(npc, weapon, front, DAMAGE, npc.combat()::strikes), "The spin has no cooldown");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void sweepsHitEnemiesAndSpareVillagers(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "minecraft:iron_sword");
        Mob front = husk(helper, new Vec3(5.5, 2, 7.0));
        Mob beside = husk(helper, new Vec3(4.7, 2, 6.9));
        LivingEntity villager = still(helper, EntityType.VILLAGER, new Vec3(6.3, 2, 6.9));
        npc.combat().engage(CombatOrders.standing(CombatSpec.of(CombatRole.MELEE))
                .inBattle(TbId.talkbox("smoke/husks"), EntityFilter.of(List.of("minecraft:husk")), EntityFilter.NONE));
        helper.succeedWhen(() -> {
            helper.assertTrue(!hurt(villager), "The sweep hurt a villager");
            helper.assertTrue(hurt(front) && hurt(beside), "The fight did not reach both enemies");
        });
    }

    @GameTest(template = ARENA)
    public static void spearsPierceTheEnemyBehind(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "fight_club:iron_spear");
        Mob front = husk(helper, new Vec3(5.5, 2, 7.0));
        Mob back = husk(helper, new Vec3(5.5, 2, 7.9));
        AbilityHooks.moves().orElseThrow().landed(npc, npc.getMainHandItem(), front, DAMAGE, npc.combat()::strikes);
        helper.assertTrue(hurt(back), "The spear did not pierce");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void daggersFlyForTheNpcFilesDamage(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "fight_club:iron_dagger", new Vec3(5.5, 2, 1.5));
        Mob husk = husk(helper, new Vec3(5.5, 2, 7.5));
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        float[] dealt = new float[1];
        Consumer<LivingIncomingDamageEvent> watch = event -> {
            if (event.getEntity() == husk) {
                dealt[0] = event.getAmount();
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, watch);
        helper.assertTrue(AbilityHooks.moves().orElseThrow().open(npc, npc.getMainHandItem(), husk, DAMAGE, npc.combat()::strikes),
                "The NPC did not throw its dagger");
        helper.assertTrue(!npc.getMainHandItem().isEmpty(), "The NPC lost its dagger");
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(DaggerProjectile.class, npc.getBoundingBox().inflate(3)).isEmpty(), "No dagger flew");
        helper.succeedWhen(() -> {
            helper.assertTrue(hurt(husk), "The dagger missed");
            NeoForge.EVENT_BUS.unregister(watch);
            helper.assertTrue(dealt[0] == DAMAGE, "The dagger dealt " + dealt[0] + " instead of the NPC file's " + DAMAGE);
        });
    }

    @GameTest(template = ARENA)
    public static void swordsBlockFromTheFrontOnly(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "minecraft:iron_sword");
        npc.setYRot(0);
        Mob front = husk(helper, new Vec3(5.5, 2, 7.5));
        Mob back = husk(helper, new Vec3(5.5, 2, 3.5));
        withoutCrits(front);
        withoutCrits(back);
        float[] behind = losses(npc, back);
        helper.assertTrue(behind[0] > behind[1] - 0.1F, "The NPC blocked a hit from behind: " + behind[0] + " to " + behind[1]);
        npc.setPos(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        float[] ahead = losses(npc, front);
        Talkbox.LOGGER.info("Sword block test: lost {} to {} from the front, {} from behind", ahead[0], ahead[1], behind[1]);
        helper.assertTrue(ahead[0] < ahead[1] - 0.5F, "The NPC never blocked in 60 hits: lost " + ahead[0] + " to " + ahead[1] + " health, from behind "
                + behind[1] + ", holding " + npc.getMainHandItem() + ", engaged " + npc.combat().engaged() + ", yaw " + npc.getYRot());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void hitsTriggerEnchantments(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "minecraft:iron_sword");
        npc.getMainHandItem().enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.FIRE_ASPECT), 1);
        Mob husk = husk(helper, new Vec3(5.5, 2, 7.0));
        WeaponEffects.apply(npc, npc.getMainHandItem(), husk, npc.damageSources().mobAttack(npc));
        helper.assertTrue(husk.getRemainingFireTicks() > 0, "Fire Aspect did nothing");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void npcsCannotHurtTheirOwnSide(GameTestHelper helper) {
        TalkboxNpcEntity npc = fighter(helper, "minecraft:iron_sword");
        TalkboxNpcEntity friend = fighter(helper, "minecraft:iron_sword", new Vec3(7.5, 2, 5.5));
        Mob husk = husk(helper, new Vec3(5.5, 2, 7.5));
        helper.assertTrue(!friend.hurt(npc.damageSources().mobAttack(npc), DAMAGE), "An NPC hurt its ally");
        helper.assertTrue(husk.hurt(npc.damageSources().mobAttack(npc), DAMAGE), "An NPC could not hurt an enemy");
        helper.succeed();
    }

    private static void withoutCrits(Mob mob) {
        BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("apothic_attributes", "crit_chance"))
                .map(mob::getAttribute).ifPresent(chance -> chance.setBaseValue(0));
    }

    private static float[] losses(TalkboxNpcEntity npc, Mob from) {
        float least = Float.MAX_VALUE;
        float most = 0;
        Vec3 stand = npc.position();
        for (int hit = 0; hit < 60; hit++) {
            npc.invulnerableTime = 0;
            npc.setPos(stand);
            npc.setYRot(0);
            npc.setHealth(npc.getMaxHealth());
            float before = npc.getHealth();
            if (npc.hurt(npc.damageSources().mobAttack(from), DAMAGE)) {
                least = Math.min(least, before - npc.getHealth());
                most = Math.max(most, before - npc.getHealth());
            }
        }
        return new float[] {least, most};
    }

    private static boolean hurt(LivingEntity entity) {
        return entity.getHealth() < entity.getMaxHealth();
    }

    private static TalkboxNpcEntity fighter(GameTestHelper helper, String weapon) {
        return fighter(helper, weapon, new Vec3(5.5, 2, 5.5));
    }

    private static TalkboxNpcEntity fighter(GameTestHelper helper, String weapon, Vec3 at) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        TalkboxNpcEntity npc = helper.spawn(TalkboxObjects.npcEntityType(), at);
        npc.setInvulnerable(false);
        npc.combat().engage(CombatOrders.standing(CombatSpec.of(CombatRole.MELEE)));
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(weapon));
        helper.assertTrue(weapon.equals("minecraft:air") || item != Items.AIR, "No item " + weapon);
        npc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        return npc;
    }

    private static Mob husk(GameTestHelper helper, Vec3 at) {
        return still(helper, EntityType.HUSK, at);
    }

    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawn(type, at);
        mob.setNoAi(true);
        return mob;
    }
}
