package com.craisinlord.talkbox.compat.fightclub;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.combat.CombatProjectile;
import com.craisinlord.fightclub.combat.CombatSounds;
import com.craisinlord.fightclub.combat.CombatVanillaRules;
import com.craisinlord.fightclub.combat.WeaponKind;
import com.craisinlord.fightclub.combat.WeaponSpec;
import com.craisinlord.fightclub.combat.WeaponSpecs;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.NpcCombat;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public final class FightClubIntegration implements Integration {
    private static final float BLOCK_CHANCE = 0.35F;
    private static final int BLOCK_COOLDOWN_TICKS = 40;
    private static final Map<TalkboxNpcEntity, Long> NEXT_BLOCK = new WeakHashMap<>();

    @Override
    public void register(TbLog log) {
        AbilityHooks.moves(new FightClubMoves());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, FightClubIntegration::incoming);
    }

    private static void incoming(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof CombatProjectile && source.getEntity() instanceof TalkboxNpcEntity thrower && thrower.combat().engaged()) {
            event.setAmount((float) thrower.combat().orders().spec().attackDamage());
        }
        if (event.getEntity() instanceof TalkboxNpcEntity npc && event.getAmount() > 0 && npc.level() instanceof ServerLevel level) {
            float kept = block(level, npc, source);
            if (kept < 1.0F) {
                event.setAmount(event.getAmount() * kept);
            }
        }
    }

    private static float block(ServerLevel level, TalkboxNpcEntity npc, DamageSource source) {
        NpcCombat combat = npc.combat();
        Entity from = source.getDirectEntity();
        if (from == null || !combat.engaged() || combat.downed() || !combat.orders().spec().fightClub() || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
            return 1.0F;
        }
        CombatRole role = combat.orders().spec().role();
        if (role != CombatRole.MELEE && role != CombatRole.GUARD) {
            return 1.0F;
        }
        ItemStack weapon = npc.getMainHandItem();
        if (!CombatConfig.enabled(CombatConfig.SWORD_BLOCKING) || WeaponKind.of(weapon) != WeaponKind.SWORD) {
            return 1.0F;
        }
        WeaponSpec spec = CombatVanillaRules.swordSpec(weapon);
        if (spec == null) {
            spec = WeaponSpecs.getOrLoadBuiltin("iron", "sword");
        }
        if (spec == null || !spec.blocking() || !facing(npc, from, spec.blockingAngleDegrees())) {
            return 1.0F;
        }
        long now = level.getGameTime();
        if (now < NEXT_BLOCK.getOrDefault(npc, 0L) || npc.getRandom().nextFloat() >= BLOCK_CHANCE) {
            return 1.0F;
        }
        NEXT_BLOCK.put(npc, now + BLOCK_COOLDOWN_TICKS);
        FightClubMoves.sound(level, npc, CombatSounds.SWORD_BLOCK);
        return spec.blockingDamageMultiplier();
    }

    private static boolean facing(TalkboxNpcEntity npc, Entity from, double degrees) {
        Vec3 to = from.position().subtract(npc.position()).multiply(1.0, 0.0, 1.0);
        if (to.lengthSqr() < 1.0E-4) {
            return true;
        }
        double dot = Vec3.directionFromRotation(0.0F, npc.getYRot()).dot(to.normalize());
        return dot >= Math.cos(Math.toRadians(degrees * 0.5));
    }
}
