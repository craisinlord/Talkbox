package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.ship.VoyageSpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record BehaviorPlan(
        Activity idle,
        boolean idleExplicit,
        HomeSpec home,
        double homeRadius,
        Map<String, PlaceRef> places,
        PlaceRef idleAt,
        PatrolSpec patrol,
        List<ScheduleBlock> schedule,
        double speed,
        double wanderSpeed,
        boolean sleepAtNight,
        VoyageSpec voyage) {
    public static final double DEFAULT_SPEED = 1.0;
    public static final double DEFAULT_WANDER_SPEED = 0.6;
    public static final double MIN_HOME_RADIUS = 8.0;
    public static final double HOME_RADIUS_MARGIN = 4.0;
    public static final double MAX_SPEED = 3.0;
    public static final BehaviorPlan DEFAULT = from(NpcDefinition.Behavior.DEFAULT);

    public BehaviorPlan {
        idle = idle == null ? Activity.STANDING : idle;
        home = home == null ? HomeSpec.AT_SPAWN : home;
        places = places == null ? Map.of() : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(places));
        idleAt = idleAt == null ? PlaceRef.HOME : idleAt;
        schedule = schedule == null ? List.of() : List.copyOf(schedule);
        speed = speed <= 0 ? DEFAULT_SPEED : speed;
        wanderSpeed = wanderSpeed <= 0 ? DEFAULT_WANDER_SPEED : wanderSpeed;
        homeRadius = homeRadius <= 0 ? defaultHomeRadius(idle) : homeRadius;
    }

    public BehaviorPlan(Activity idle, boolean idleExplicit, HomeSpec home, double homeRadius, Map<String, PlaceRef> places, PlaceRef idleAt,
            PatrolSpec patrol, List<ScheduleBlock> schedule, double speed, double wanderSpeed, boolean sleepAtNight) {
        this(idle, idleExplicit, home, homeRadius, places, idleAt, patrol, schedule, speed, wanderSpeed, sleepAtNight, null);
    }

    public static BehaviorPlan from(NpcDefinition.Behavior behavior) {
        NpcDefinition.Behavior source = behavior == null ? NpcDefinition.Behavior.DEFAULT : behavior;
        Activity idle = legacyIdle(source.idle(), source.wanderRadius(), DEFAULT_WANDER_SPEED);
        return new BehaviorPlan(idle, false, HomeSpec.AT_SPAWN, 0, Map.of(), PlaceRef.HOME, null, List.of(), DEFAULT_SPEED,
                DEFAULT_WANDER_SPEED, false);
    }

    public static Activity legacyIdle(String name, double wanderRadius, double wanderSpeed) {
        if (name == null) {
            return Activity.STANDING;
        }
        switch (name) {
            case Activity.WANDER:
                return new Activity.Wander(wanderRadius, wanderSpeed);
            case Activity.SIT:
                return new Activity.Sit();
            case Activity.SLEEP:
                return new Activity.Sleep();
            case Activity.VANILLA:
                return new Activity.Vanilla();
            default:
                return Activity.STANDING;
        }
    }

    public static double defaultHomeRadius(Activity idle) {
        double wander = idle instanceof Activity.Wander w ? w.radius() : 0;
        return Math.max(MIN_HOME_RADIUS, wander + HOME_RADIUS_MARGIN);
    }

    public Optional<PlaceRef> place(String name) {
        return Optional.ofNullable(places.get(name));
    }

    public boolean hasSchedule() {
        return !schedule.isEmpty();
    }
}
