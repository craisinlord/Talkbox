package com.craisinlord.talkbox.core.behavior;

import java.util.List;
import java.util.Objects;

public record LeadRequest(PlaceRef to, List<PlaceRef> via, double speed, double waitDistance, double resumeDistance, double arriveDistance,
        int giveUpTicks, DirectiveHook onArrive, DirectiveHook onGiveUp, Then then) {
    public static final double DEFAULT_SPEED = 0.9;
    public static final double DEFAULT_WAIT = 8;
    public static final double DEFAULT_RESUME = 4;
    public static final double DEFAULT_ARRIVE = 3;
    public static final int DEFAULT_GIVE_UP_SECONDS = 300;

    public LeadRequest {
        Objects.requireNonNull(to, "to");
        via = via == null ? List.of() : List.copyOf(via);
        onArrive = onArrive == null ? DirectiveHook.NONE : onArrive;
        onGiveUp = onGiveUp == null ? DirectiveHook.NONE : onGiveUp;
        then = then == null ? Then.STAY : then;
    }
}
