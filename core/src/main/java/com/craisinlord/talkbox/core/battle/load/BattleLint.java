package com.craisinlord.talkbox.core.battle.load;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import com.craisinlord.talkbox.core.load.lint.TargetCheck;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class BattleLint {
    private BattleLint() {}

    public static void check(BattleDefinition battle, ContentSet content, ParseContext ctx) {
        TargetCheck targets = new TargetCheck(content);
        LintSink sink = LintSink.of(ctx);
        target(battle.onStart(), "on_start", ctx, targets, sink);
        target(battle.onWin(), "on_win", ctx, targets, sink);
        target(battle.onLose(), "on_lose", ctx, targets, sink);
        target(battle.arrive().sequence(), "arrive.sequence", ctx, targets, sink);
        if (battle.allies().isEmpty() && battle.enemiesSpawn().isEmpty()) {
            ctx.warn("This battle has no \"allies\" and no \"enemies_spawn\"; it only tracks its end condition");
        }
        if (battle.endWhen() == BattleDefinition.EndWhen.MANUAL && battle.timeLimitTicks() == 0) {
            ctx.at("end_when").info("This battle ends only through talkbox:end_battle");
        }
        if (battle.endWhen() == BattleDefinition.EndWhen.ENEMIES_DEAD && battle.enemiesSpawn().isEmpty()) {
            ctx.at("end_when").warn("\"enemies_dead\" without \"enemies_spawn\" ends the battle as soon as it starts; set \"end_when\"");
        }
        if (battle.start() == null) {
            ctx.at("start").info("No \"start\"; start this battle with the talkbox:start_battle action");
        }
        if (battle.where().anchor() == BattleDefinition.Anchor.POS && battle.where().dimension() == null) {
            ctx.at("where").info("\"pos\" without \"dimension\" uses the dimension the player is in");
        }
        if (battle.where().structure() != null && battle.timeLimitTicks() == 0) {
            ctx.at("where").at("structure").info("The battle waits until the player stands inside " + battle.where().structure()
                    + "; until then the player cannot start another battle. Add a \"time_limit\" to give up");
        }
        Set<TbId> real = new HashSet<>();
        int fixed = 0;
        for (int i = 0; i < battle.allies().size(); i++) {
            BattleDefinition.AllyEntry ally = battle.allies().get(i);
            ParseContext at = ctx.at("allies").at(i);
            if (ally.kind() == BattleDefinition.AllyKind.ENTITY) {
                fixed += ally.count().expression() == null ? ally.resolve(null) : 0;
                continue;
            }
            fixed += ally.kind() == BattleDefinition.AllyKind.NPC ? 1 : ally.count().expression() == null ? ally.resolve(null) : 0;
            String key = ally.kind() == BattleDefinition.AllyKind.NPC ? "npc" : "template";
            Optional<NpcDefinition> npc = content.npc(ally.id());
            if (npc.isEmpty()) {
                at.at(key).error("Unknown NPC '" + ally.id() + "'");
                continue;
            }
            if (ally.kind() == BattleDefinition.AllyKind.NPC && !real.add(ally.id())) {
                at.at("npc").error("'" + ally.id() + "' is already an ally of this battle; there is only one of each character");
            }
            CombatSpec combat = npc.get().combat();
            if (combat == null) {
                at.at(key).warn("'" + ally.id() + "' has no \"combat\" block; it comes along but does not fight");
            } else if (combat.side() == CombatSide.HOSTILE) {
                at.at(key).warn("'" + ally.id() + "' is on the hostile side; as an ally it fights for the player during this battle");
            }
            if (combat != null) {
                for (String entry : battle.allEnemies().entries()) {
                    if (combat.avoid().entries().contains(entry)) {
                        at.at(key).info("'" + entry + "' is in this NPC's \"avoid\"; the battle's \"enemies\" or \"boss\" override it while the battle runs");
                    }
                }
            }
        }
        if (fixed > battle.maxAllies()) {
            ctx.at("max_allies").info(fixed + " allies are listed but \"max_allies\" is " + battle.maxAllies() + "; the later ones stay home");
        }
        for (int i = 0; i < battle.enemiesSpawn().size(); i++) {
            BattleDefinition.EnemySpawn enemy = battle.enemiesSpawn().get(i);
            if (enemy.kind() != BattleDefinition.AllyKind.ENTITY && content.npc(enemy.id()).isEmpty()) {
                ctx.at("enemies_spawn").at(i).at("npc").error("Unknown NPC '" + enemy.id() + "'");
            }
        }
    }

    private static void target(Target target, String key, ParseContext ctx, TargetCheck targets, LintSink sink) {
        if (target != null) {
            targets.check(null, target, ctx.at(key).location(), sink);
        }
    }
}
