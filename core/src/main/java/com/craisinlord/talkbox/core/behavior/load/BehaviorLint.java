package com.craisinlord.talkbox.core.behavior.load;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.DayTime;
import com.craisinlord.talkbox.core.behavior.PatrolSpec;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ScheduleBlock;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BehaviorLint {
    public static final TbId TALKBOX_NPC = TbId.talkbox("npc");
    private static final String ROOT = "behavior";

    private BehaviorLint() {}

    public static void check(NpcDefinition npc, LintSink sink) {
        BehaviorPlan plan = npc.plan();
        checkPlaces(plan, sink);
        checkPlace(plan, plan.idleAt(), ROOT + ".idle_at", sink);
        if (plan.patrol() != null) {
            checkPatrol(plan, plan.patrol(), ROOT + ".patrol", sink);
        }
        if (npc.behavior().respawn() != null) {
            checkPlace(plan, npc.behavior().respawn().at(), ROOT + ".respawn.at", sink);
        }
        checkWander(plan.idle(), ROOT + ".wander_radius", sink);
        List<ScheduleBlock> schedule = plan.schedule();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < schedule.size(); i++) {
            ScheduleBlock block = schedule.get(i);
            String at = location(block, i);
            if (!ids.add(block.id())) {
                sink.error(at + ".id", "Duplicate schedule block id '" + block.id() + "'");
            }
            checkPlace(plan, block.at(), at + ".at", sink);
            if (block.activity() instanceof Activity.Patrol patrol && patrol.spec() != plan.patrol()) {
                checkPatrol(plan, patrol.spec(), at + ".patrol", sink);
            }
            checkWander(block.activity(), at + ".wander_radius", sink);
            checkCovered(schedule, i, at, sink);
        }
        checkPoses(npc, sink);
        checkGaps(schedule, sink);
        if (plan.sleepAtNight() && plan.idle() instanceof Activity.Sleep) {
            sink.info(ROOT + ".sleep_at_night", "\"sleep_at_night\" has no visible effect when the idle is already sleep");
        }
    }

    private static String location(ScheduleBlock block, int index) {
        return block.implicit() ? ROOT + ".sleep_at_night" : ROOT + ".schedule[" + index + "]";
    }

    private static void checkPlaces(BehaviorPlan plan, LintSink sink) {
        for (Map.Entry<String, PlaceRef> entry : plan.places().entrySet()) {
            String at = ROOT + ".places." + entry.getKey();
            PlaceRef root = entry.getValue().root();
            if (root instanceof PlaceRef.Named named) {
                if (!plan.places().containsKey(named.name())) {
                    sink.error(at, "Unknown place '" + named.name() + "'");
                } else if (cycles(plan, entry.getKey())) {
                    sink.error(at, "Place '" + entry.getKey() + "' refers back to itself");
                }
            }
        }
    }

    private static boolean cycles(BehaviorPlan plan, String start) {
        Set<String> visited = new HashSet<>();
        String current = start;
        while (current != null) {
            if (!visited.add(current)) {
                return true;
            }
            PlaceRef place = plan.places().get(current);
            current = place != null && place.root() instanceof PlaceRef.Named named ? named.name() : null;
        }
        return false;
    }

    private static void checkPlace(BehaviorPlan plan, PlaceRef place, String location, LintSink sink) {
        if (place.root() instanceof PlaceRef.Named named && !plan.places().containsKey(named.name())) {
            sink.error(location, "Unknown place '" + named.name() + "'; define it under \"places\"");
        }
    }

    private static void checkPatrol(BehaviorPlan plan, PatrolSpec patrol, String location, LintSink sink) {
        List<PlaceRef> points = patrol.points();
        for (int i = 0; i < points.size(); i++) {
            checkPlace(plan, points.get(i), location + ".points[" + i + "]", sink);
        }
    }

    private static void checkWander(Activity activity, String location, LintSink sink) {
        if (activity instanceof Activity.Wander wander && wander.radius() <= 0) {
            sink.warning(location, "\"wander\" with a radius of 0 never moves; set \"wander_radius\"");
        }
    }

    private static void checkCovered(List<ScheduleBlock> schedule, int index, String location, LintSink sink) {
        ScheduleBlock block = schedule.get(index);
        for (int j = 0; j < schedule.size(); j++) {
            ScheduleBlock other = schedule.get(j);
            if (j == index || !other.unconditional()) {
                continue;
            }
            boolean wins = other.priority() > block.priority() || other.priority() == block.priority() && j < index;
            if (wins && other.coversDaysOf(block) && other.window().covers(block.window())) {
                sink.warning(location, "Schedule block '" + block.id() + "' can never be active; block '" + other.id()
                        + "' always wins during its hours");
                return;
            }
        }
    }

    private static void checkPoses(NpcDefinition npc, LintSink sink) {
        String body = poselessBody(npc);
        if (body == null) {
            return;
        }
        BehaviorPlan plan = npc.plan();
        if (plan.idleExplicit() && plan.idle().usesPose()) {
            sink.warning(ROOT + ".idle", "The " + plan.idle().name() + " pose only shows on talkbox:npc without a disguise (" + body
                    + "); the NPC stays in place");
        }
        List<ScheduleBlock> schedule = plan.schedule();
        for (int i = 0; i < schedule.size(); i++) {
            ScheduleBlock block = schedule.get(i);
            if (!block.implicit() && block.activity().usesPose()) {
                String what = block.activity() instanceof Activity.Stand ? "\"pose\"" : "The " + block.activity().name() + " pose";
                sink.warning(location(block, i), what + " only shows on talkbox:npc without a disguise (" + body + ")");
            }
        }
    }

    public static String poselessBody(NpcDefinition npc) {
        String disguised = disguisedAs(npc);
        if (disguised != null) {
            return disguised;
        }
        if (npc.autoBind() != null && !TALKBOX_NPC.equals(npc.autoBind().entityType())) {
            return "auto-bound to " + npc.autoBind().entityType();
        }
        return null;
    }

    public static String disguisedAs(NpcDefinition npc) {
        TbId disguise = npc.appearance().entityType();
        if (disguise != null && npc.appearance().model() == null && !TALKBOX_NPC.equals(disguise)) {
            return "disguised as " + disguise;
        }
        return null;
    }

    private static void checkGaps(List<ScheduleBlock> schedule, LintSink sink) {
        if (schedule.isEmpty()) {
            return;
        }
        boolean[] covered = new boolean[DayTime.DAY_LENGTH];
        for (ScheduleBlock block : schedule) {
            int length = block.window().length();
            for (int i = 0; i < length; i++) {
                covered[(block.window().from() + i) % DayTime.DAY_LENGTH] = true;
            }
        }
        for (boolean tick : covered) {
            if (!tick) {
                sink.info(ROOT + ".schedule", "The schedule has gaps; the NPC uses its default idle at \"idle_at\" then");
                return;
            }
        }
    }
}
