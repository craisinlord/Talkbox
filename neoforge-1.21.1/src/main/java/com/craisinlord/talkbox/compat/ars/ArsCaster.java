package com.craisinlord.talkbox.compat.ars;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.EntitySpellResolver;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

final class ArsCaster implements AbilityHooks.Caster {
    private static final float VELOCITY = 1.0F;
    private static final String CAST_ANIMATION = "irons_spellbooks:instant_projectile";

    @Override
    public boolean cast(LivingEntity caster, SpellCast cast, LivingEntity target, Vec3 at, boolean cosmetic) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        List<AbstractSpellPart> parts = new ArrayList<>();
        for (TbId glyph : cast.glyphs()) {
            AbstractSpellPart part = GlyphRegistry.getSpellPart(McIds.toMc(glyph));
            if (part == null) {
                return false;
            }
            parts.add(part);
        }
        if (parts.isEmpty()) {
            return false;
        }
        Spell spell = new Spell(parts);
        if (caster instanceof TalkboxNpcEntity npc) {
            npc.playAnimation(CAST_ANIMATION);
        }
        if (cosmetic) {
            level.sendParticles(ParticleTypes.WITCH, caster.getX(), caster.getY() + caster.getBbHeight() * 0.6, caster.getZ(), 30, 0.4, 0.6, 0.4, 0.1);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.NEUTRAL, 0.8F, 1.2F);
            return true;
        }
        EntitySpellResolver resolver = new EntitySpellResolver(new SpellContext(level, spell, caster, new LivingCaster(caster)));
        AbstractCastMethod method = parts.get(0) instanceof AbstractCastMethod found ? found : null;
        String shape = method == null ? "" : method.getRegistryName().getPath();
        Vec3 aim = target != null ? target.getEyePosition() : at;
        if (shape.contains("projectile") && aim != null) {
            EntityProjectileSpell projectile = new EntityProjectileSpell(level, resolver);
            Vec3 from = caster.getEyePosition();
            projectile.setPos(from.x, from.y - 0.1, from.z);
            Vec3 dir = aim.subtract(from);
            projectile.shoot(dir.x, dir.y, dir.z, VELOCITY, 0.0F);
            level.addFreshEntity(projectile);
            return true;
        }
        if (shape.contains("self") || (target == null && aim == null)) {
            resolver.onResolveEffect(level, new EntityHitResult(caster));
            return true;
        }
        if (target != null) {
            resolver.onResolveEffect(level, new EntityHitResult(target));
            return true;
        }
        resolver.onResolveEffect(level, new BlockHitResult(aim, caster.getDirection().getOpposite(), BlockPos.containing(aim), false));
        return true;
    }
}
