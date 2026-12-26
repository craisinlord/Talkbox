package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.core.ability.SpellSpec;
import com.craisinlord.talkbox.core.ability.SpellTarget;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class NpcSpells {
    private static final int ALLY_SCAN_TICKS = 10;

    private final LivingEntity caster;
    private List<SpellSpec> spells = List.of();
    private long[] readyAt = new long[0];

    public NpcSpells(LivingEntity caster) {
        this.caster = caster;
    }

    public void use(List<SpellSpec> replacement) {
        if (replacement.equals(spells)) {
            return;
        }
        spells = List.copyOf(replacement);
        readyAt = new long[spells.size()];
    }

    public void clear() {
        use(List.of());
    }

    public boolean any() {
        return !spells.isEmpty();
    }

    public boolean tryCast(Entity enemy, double defaultRange, Function<Double, LivingEntity> hurtAlly) {
        if (spells.isEmpty()) {
            return false;
        }
        long now = caster.level().getGameTime();
        for (int i = 0; i < spells.size(); i++) {
            if (now < readyAt[i]) {
                continue;
            }
            SpellSpec spell = spells.get(i);
            double range = spell.range() > 0 ? spell.range() : defaultRange;
            LivingEntity target = target(spell, enemy, range, hurtAlly);
            if (target == null) {
                if (spell.target() == SpellTarget.ALLY) {
                    readyAt[i] = now + ALLY_SCAN_TICKS;
                }
                continue;
            }
            Vec3 at = new Vec3(target.getX(), target.getY(0.5), target.getZ());
            if (AbilityStage.cast(caster, spell.cast(), target, at, false)) {
                readyAt[i] = now + spell.cooldownTicks();
                return true;
            }
            readyAt[i] = now + Math.max(20, spell.cooldownTicks());
        }
        return false;
    }

    private LivingEntity target(SpellSpec spell, Entity enemy, double range, Function<Double, LivingEntity> hurtAlly) {
        if (spell.target() == SpellTarget.SELF) {
            return share(caster) < spell.healthBelow() || !spell.wantsHurt() ? caster : null;
        }
        if (spell.target() == SpellTarget.ALLY) {
            return hurtAlly.apply(spell.wantsHurt() ? spell.healthBelow() : 0.99);
        }
        if (!(enemy instanceof LivingEntity living) || !living.isAlive() || caster.distanceTo(living) > range) {
            return null;
        }
        if (spell.wantsHurt() && share(living) >= spell.healthBelow()) {
            return null;
        }
        return living;
    }

    private static double share(LivingEntity living) {
        return living.getHealth() / Math.max(1.0F, living.getMaxHealth());
    }
}
