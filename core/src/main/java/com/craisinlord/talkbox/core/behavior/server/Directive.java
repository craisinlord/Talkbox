package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.DirectiveHook;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public sealed interface Directive {
    UUID player();

    record WalkTo(Vec3 target, double speed, Then then, UUID player, TbId awaitEvent, boolean home) implements Directive {
        public WalkTo {
            Objects.requireNonNull(target, "target");
            then = then == null ? Then.STAY : then;
        }
    }

    record Follow(UUID player, double distance, double speed, double teleportDistance, long untilTick) implements Directive {
        public Follow {
            Objects.requireNonNull(player, "player");
        }
    }

    record Ally(UUID player, double distance, double speed, double teleportDistance, long untilTick, boolean crossDimensions) implements Directive {
        public Ally {
            Objects.requireNonNull(player, "player");
        }
    }

    record Lead(UUID player, List<Vec3> waypoints, double speed, double waitDistance, double resumeDistance, double arriveDistance,
            long giveUpTick, DirectiveHook onArrive, DirectiveHook onGiveUp, Then then) implements Directive {
        public Lead {
            Objects.requireNonNull(player, "player");
            waypoints = List.copyOf(waypoints);
            if (waypoints.isEmpty()) {
                throw new IllegalArgumentException("A lead needs at least one waypoint");
            }
            onArrive = onArrive == null ? DirectiveHook.NONE : onArrive;
            onGiveUp = onGiveUp == null ? DirectiveHook.NONE : onGiveUp;
            then = then == null ? Then.STAY : then;
        }

        public Vec3 destination() {
            return waypoints.get(waypoints.size() - 1);
        }
    }
}
