package com.craisinlord.talkbox.core.battle;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.BattleArea;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.Expression;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record BattleDefinition(
        TbId id,
        int format,
        TriggerSet start,
        Where where,
        Arrive arrive,
        List<AllyEntry> allies,
        int maxAllies,
        EntityFilter boss,
        EndWhen endWhen,
        int timeLimitTicks,
        Target onStart,
        Target onWin,
        Target onLose,
        PlayerDeath onPlayerDeath,
        After after,
        EntityFilter enemies,
        List<EnemySpawn> enemiesSpawn,
        double bossHealthPerAlly) {
    public static final int CURRENT_FORMAT = 1;
    public static final int DEFAULT_MAX_ALLIES = 16;
    public static final int MAX_ALLIES = 32;
    public static final int MAX_ENEMIES = 64;

    public BattleDefinition {
        Objects.requireNonNull(id, "id");
        where = where == null ? Where.PLAYER : where;
        arrive = arrive == null ? Arrive.DEFAULT : arrive;
        allies = allies == null ? List.of() : List.copyOf(allies);
        boss = boss == null ? EntityFilter.NONE : boss;
        endWhen = endWhen == null ? (boss.isEmpty() ? EndWhen.ENEMIES_DEAD : EndWhen.BOSS_DEAD) : endWhen;
        onPlayerDeath = onPlayerDeath == null ? PlayerDeath.HOLD : onPlayerDeath;
        after = after == null ? After.RETURN_HOME : after;
        enemies = enemies == null ? EntityFilter.NONE : enemies;
        enemiesSpawn = enemiesSpawn == null ? List.of() : List.copyOf(enemiesSpawn);
    }

    public EntityFilter allEnemies() {
        return enemies.plus(boss);
    }

    public enum Anchor { PLAYER, POS }

    public record Where(Anchor anchor, Vec3 pos, TbId dimension, String structure, double radius) {
        public static final Where PLAYER = new Where(Anchor.PLAYER, null, null);

        public Where {
            Objects.requireNonNull(anchor, "anchor");
            structure = structure == null || structure.isEmpty() ? null : structure;
            radius = radius > 0 ? radius : BattleArea.DEFAULT_RADIUS;
        }

        public Where(Anchor anchor, Vec3 pos, TbId dimension) {
            this(anchor, pos, dimension, null, BattleArea.DEFAULT_RADIUS);
        }
    }

    public enum ArriveStyle {
        PORTAL, WALK, INSTANT, WAYSTONE;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static ArriveStyle byName(String name) {
            for (ArriveStyle style : values()) {
                if (style.serializedName().equals(name)) {
                    return style;
                }
            }
            return null;
        }
    }

    public record Arrive(ArriveStyle style, double spread, int delayEachTicks, Target sequence) {
        public static final double DEFAULT_SPREAD = 6;
        public static final int DEFAULT_DELAY_TICKS = 8;
        public static final Arrive DEFAULT = new Arrive(ArriveStyle.PORTAL, DEFAULT_SPREAD, DEFAULT_DELAY_TICKS, null);

        public Arrive {
            style = style == null ? ArriveStyle.PORTAL : style;
        }
    }

    public enum AllyKind { NPC, TEMPLATE, ENTITY }

    public record Count(int fixed, Expression expression) {
        public static final Count ONE = new Count(1, null);

        public int resolve(EvalContext ctx) {
            if (expression == null) {
                return fixed;
            }
            try {
                double value = expression.evaluate(ctx).asNumber();
                return Double.isFinite(value) ? (int) Math.max(0, Math.min(MAX_ENEMIES, Math.floor(value))) : 0;
            } catch (RuntimeException e) {
                return 0;
            }
        }
    }

    public record AllyEntry(AllyKind kind, TbId id, Count count, int max, Condition when, CombatRole role) {
        public AllyEntry {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
            count = count == null ? Count.ONE : count;
            when = when == null ? Condition.ALWAYS : when;
        }

        public int resolve(EvalContext ctx) {
            int resolved = kind == AllyKind.NPC ? 1 : count.resolve(ctx);
            return max > 0 ? Math.min(max, resolved) : resolved;
        }
    }

    public record EnemySpawn(AllyKind kind, TbId id, Count count, int max, Condition when, double spread) {
        public EnemySpawn {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
            count = count == null ? Count.ONE : count;
            when = when == null ? Condition.ALWAYS : when;
        }

        public int resolve(EvalContext ctx) {
            int resolved = count.resolve(ctx);
            return max > 0 ? Math.min(max, resolved) : resolved;
        }
    }

    public enum EndWhen {
        BOSS_DEAD, ENEMIES_DEAD, MANUAL;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static EndWhen byName(String name) {
            for (EndWhen value : values()) {
                if (value.serializedName().equals(name)) {
                    return value;
                }
            }
            return null;
        }
    }

    public enum PlayerDeath {
        HOLD, RETREAT;

        public static PlayerDeath byName(String name) {
            for (PlayerDeath value : values()) {
                if (value.name().toLowerCase(Locale.ROOT).equals(name)) {
                    return value;
                }
            }
            return null;
        }
    }

    public enum After {
        RETURN_HOME;

        public static After byName(String name) {
            return "return_home".equals(name) ? RETURN_HOME : null;
        }
    }
}
