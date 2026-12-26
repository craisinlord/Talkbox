package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.ability.SpellSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.List;
import java.util.Objects;

public record CombatSpec(
        CombatRole role,
        CombatSide side,
        TbId weapon,
        double attackDamage,
        double attackSpeed,
        double range,
        double health,
        double armor,
        EntityFilter targets,
        EntityFilter avoid,
        Downed downed,
        Projectile projectile,
        TbId onAttack,
        List<SpellSpec> spells,
        boolean betterCombat,
        boolean combatRoll,
        boolean fightClub) {
    public static final double DEFAULT_DAMAGE = 4;
    public static final double DEFAULT_ATTACK_SPEED = 1;
    public static final double DEFAULT_HEALTH = 20;
    public static final double DEFAULT_ARMOR = 0;
    public static final double MAX_RANGE = 64;
    public static final double MAX_HEALTH = 1024;
    public static final double MAX_ARMOR = 30;
    public static final double MAX_ATTACK_SPEED = 20;
    public static final int TICKS_PER_SECOND = 20;
    public static final TbId BOW = TbId.of("minecraft", "bow");
    public static final TbId CROSSBOW = TbId.of("minecraft", "crossbow");
    public static final TbId TRIDENT = TbId.of("minecraft", "trident");

    public CombatSpec {
        Objects.requireNonNull(role, "role");
        side = side == null ? CombatSide.PLAYER : side;
        targets = targets == null ? EntityFilter.NONE : targets;
        avoid = avoid == null ? EntityFilter.NONE : avoid;
        range = range > 0 ? range : role.defaultRange();
        spells = spells == null ? List.of() : List.copyOf(spells);
    }

    public CombatSpec(CombatRole role, CombatSide side, TbId weapon, double attackDamage, double attackSpeed, double range, double health,
            double armor, EntityFilter targets, EntityFilter avoid, Downed downed, Projectile projectile, TbId onAttack) {
        this(role, side, weapon, attackDamage, attackSpeed, range, health, armor, targets, avoid, downed, projectile, onAttack, List.of(), true, true, true);
    }

    public CombatSpec(CombatRole role, CombatSide side, TbId weapon, double attackDamage, double attackSpeed, double range, double health,
            double armor, EntityFilter targets, EntityFilter avoid, Downed downed, Projectile projectile, TbId onAttack, List<SpellSpec> spells,
            boolean betterCombat) {
        this(role, side, weapon, attackDamage, attackSpeed, range, health, armor, targets, avoid, downed, projectile, onAttack, spells, betterCombat,
                true, true);
    }

    public boolean casts() {
        return !spells.isEmpty();
    }

    public static CombatSpec of(CombatRole role) {
        return new CombatSpec(role, CombatSide.PLAYER, null, DEFAULT_DAMAGE, DEFAULT_ATTACK_SPEED, role.defaultRange(), DEFAULT_HEALTH, DEFAULT_ARMOR,
                EntityFilter.NONE, EntityFilter.NONE, null, null, null);
    }

    public CombatSpec withRole(CombatRole replacement) {
        if (replacement == null || replacement == role) {
            return this;
        }
        return new CombatSpec(replacement, side, weapon, attackDamage, attackSpeed, range == role.defaultRange() ? replacement.defaultRange() : range,
                health, armor, targets, avoid, downed, projectile, onAttack, spells, betterCombat, combatRoll, fightClub);
    }

    public CombatSpec withSide(CombatSide replacement) {
        if (replacement == null || replacement == side) {
            return this;
        }
        return new CombatSpec(role, replacement, weapon, attackDamage, attackSpeed, range, health, armor, targets, avoid, downed, projectile, onAttack,
                spells, betterCombat, combatRoll, fightClub);
    }

    public int attackCooldownTicks() {
        return Math.max(1, (int) Math.round(TICKS_PER_SECOND / attackSpeed));
    }

    public TbId weaponOrDefault() {
        if (weapon != null) {
            return weapon;
        }
        return role == CombatRole.RANGED ? BOW : null;
    }

    public record Downed(double at, int recoverAfterTicks, Escape escape) {
        public static final double DEFAULT_AT = 0.1;
        public static final int DEFAULT_RECOVER_TICKS = 20 * TICKS_PER_SECOND;
        public static final double RECOVERED_SHARE = 0.5;
        public static final Downed DEFAULT = new Downed(DEFAULT_AT, DEFAULT_RECOVER_TICKS);

        public Downed(double at, int recoverAfterTicks) {
            this(at, recoverAfterTicks, null);
        }

        public boolean escapes() {
            return escape != null;
        }

        public float threshold(float maxHealth) {
            return (float) Math.max(1.0, maxHealth * at);
        }

        public boolean shouldGoDown(float health, float maxHealth) {
            return health <= threshold(maxHealth);
        }

        public float recoveredHealth(float maxHealth) {
            return (float) Math.max(threshold(maxHealth) + 1.0, maxHealth * RECOVERED_SHARE);
        }

        public boolean recovers() {
            return recoverAfterTicks > 0;
        }
    }

    public record Escape(String effect, Condition hideUntil, int hideTicks) {
        public static final String SMOKE = "smoke";
        public static final String PORTAL = "portal";
        public static final String NONE = "none";
        public static final List<String> EFFECTS = List.of(SMOKE, PORTAL, NONE);
        public static final int DEFAULT_HIDE_TICKS = 5 * 60 * TICKS_PER_SECOND;
        public static final Escape DEFAULT = new Escape(SMOKE, null, DEFAULT_HIDE_TICKS);

        public Escape {
            effect = effect == null ? SMOKE : effect;
            hideTicks = Math.max(0, hideTicks);
        }

        public boolean hides() {
            return hideUntil != null || hideTicks > 0;
        }
    }

    public record Projectile(TbId entity, double speed, double damage, int cooldownTicks) {
        public static final double DEFAULT_SPEED = 1.6;
        public static final int DEFAULT_COOLDOWN_TICKS = 40;

        public Projectile {
            Objects.requireNonNull(entity, "entity");
        }
    }
}
