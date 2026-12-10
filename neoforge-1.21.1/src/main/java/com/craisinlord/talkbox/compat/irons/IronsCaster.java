package com.craisinlord.talkbox.compat.irons;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class IronsCaster implements AbilityHooks.Caster {
    @Override
    public boolean cast(LivingEntity caster, SpellCast cast, LivingEntity target, Vec3 at, boolean cosmetic) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        AbstractSpell spell = SpellRegistry.getSpell(McIds.toMc(cast.spell()));
        if (spell == null || spell == SpellRegistry.none()) {
            return false;
        }
        int spellLevel = Mth.clamp(cast.level(), spell.getMinLevel(), spell.getMaxLevel());
        Vec3 aim = target != null ? target.getEyePosition() : at;
        if (aim != null) {
            face(caster, aim);
        }
        animate(caster, spell);
        if (cosmetic) {
            spell.playSound(spell.getCastFinishSound(), caster);
            level.sendParticles(ParticleTypes.ENCHANT, caster.getX(), caster.getY() + caster.getBbHeight() * 0.6, caster.getZ(), 40, 0.4, 0.6, 0.4, 0.6);
            return true;
        }
        MagicData magic = MagicData.getPlayerMagicData(caster);
        magic.getSyncedData();
        if (target != null) {
            magic.setAdditionalCastData(new TargetEntityCastData(target));
        }
        try {
            spell.onServerPreCast(level, spellLevel, caster, magic);
            spell.onCast(level, spellLevel, caster, CastSource.MOB, magic);
            spell.onServerCastComplete(level, spellLevel, caster, magic, false);
        } finally {
            magic.resetAdditionalCastData();
        }
        return true;
    }

    private static void animate(LivingEntity caster, AbstractSpell spell) {
        if (!(caster instanceof TalkboxNpcEntity npc)) {
            return;
        }
        Optional<ResourceLocation> animation = playable(spell.getCastStartAnimation());
        if (animation.isEmpty()) {
            animation = playable(spell.getCastFinishAnimation());
        }
        animation.ifPresent(id -> npc.playAnimation(id.toString()));
    }

    private static Optional<ResourceLocation> playable(AnimationHolder holder) {
        return holder == null || holder.isPass ? Optional.empty() : holder.getForPlayer();
    }

    private static void face(LivingEntity caster, Vec3 aim) {
        Vec3 eye = caster.getEyePosition();
        double dx = aim.x - eye.x;
        double dy = aim.y - eye.y;
        double dz = aim.z - eye.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, flat) * Mth.RAD_TO_DEG);
        caster.setYRot(yaw);
        caster.setYHeadRot(yaw);
        caster.yBodyRot = yaw;
        caster.setXRot(pitch);
        caster.yRotO = yaw;
        caster.xRotO = pitch;
    }
}
