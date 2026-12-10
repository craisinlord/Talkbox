package com.craisinlord.talkbox.core.battle;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatSide;

public interface BattleAccess {
    BattleAccess NONE = new BattleAccess() {};

    enum Outcome { WON, LOST }

    default boolean active(TbId battle) {
        return false;
    }

    default int started(TbId battle) {
        return 0;
    }

    default int won(TbId battle) {
        return 0;
    }

    default int lost(TbId battle) {
        return 0;
    }

    default boolean start(TbId battle) {
        return false;
    }

    default boolean end(TbId battle, Outcome outcome) {
        return false;
    }

    default CombatSide side(TbId npc) {
        return CombatSide.PLAYER;
    }

    default boolean setSide(TbId npc, CombatSide sideOrNull) {
        return false;
    }

    default int escapes(TbId npc) {
        return 0;
    }
}
