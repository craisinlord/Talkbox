package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.function.Predicate;

public final class TargetRules {
    public enum Verdict { ATTACK, IGNORE, NEVER }

    public enum Priority {
        NONE(0),
        AGGRESSOR(1),
        TARGET(2),
        ENEMY(3),
        CRYSTAL(4),
        BOSS(5);

        private final int weight;

        Priority(int weight) {
            this.weight = weight;
        }

        public int weight() {
            return weight;
        }
    }

    public record Candidate(TbId type, Predicate<TbId> tags, CombatSide side, boolean player, boolean aggressor, boolean friendly) {
        public static Candidate mob(TbId type, Predicate<TbId> tags, boolean aggressor) {
            return new Candidate(type, tags, null, false, aggressor, false);
        }

        public static Candidate npc(TbId type, CombatSide side, boolean aggressor) {
            return new Candidate(type, tag -> false, side, false, aggressor, false);
        }

        public static Candidate player(boolean aggressor) {
            return new Candidate(PLAYER_TYPE, tag -> false, CombatSide.PLAYER, true, aggressor, false);
        }
    }

    public static final TbId PLAYER_TYPE = TbId.of("minecraft", "player");
    public static final TbId END_CRYSTAL = TbId.of("minecraft", "end_crystal");
    public static final TbId ENDER_DRAGON = TbId.of("minecraft", "ender_dragon");

    private TargetRules() {}

    public static Verdict judge(CombatOrders orders, Candidate candidate) {
        return priority(orders, candidate) == Priority.NONE ? verdictWithoutPriority(orders, candidate) : Verdict.ATTACK;
    }

    private static Verdict verdictWithoutPriority(CombatOrders orders, Candidate candidate) {
        return isNever(orders, candidate) ? Verdict.NEVER : Verdict.IGNORE;
    }

    public static Priority priority(CombatOrders orders, Candidate candidate) {
        if (isNever(orders, candidate)) {
            return Priority.NONE;
        }
        CombatSide mine = orders.side();
        if (orders.boss().matches(candidate.type(), candidate.tags())) {
            return Priority.BOSS;
        }
        if (orders.enemies().matches(candidate.type(), candidate.tags())) {
            return Priority.ENEMY;
        }
        if (candidate.side() != null && candidate.side() != mine) {
            return candidate.player() ? Priority.TARGET : Priority.ENEMY;
        }
        if (orders.spec().targets().matches(candidate.type(), candidate.tags())) {
            return END_CRYSTAL.equals(candidate.type()) ? Priority.CRYSTAL : Priority.TARGET;
        }
        if (candidate.aggressor()) {
            return Priority.AGGRESSOR;
        }
        return Priority.NONE;
    }

    private static boolean isNever(CombatOrders orders, Candidate candidate) {
        if (candidate.friendly()) {
            return true;
        }
        if (candidate.side() != null && candidate.side() == orders.side()) {
            return true;
        }
        if (candidate.player() && orders.side() == CombatSide.PLAYER) {
            return true;
        }
        return orders.avoids(candidate.type(), candidate.tags());
    }
}
