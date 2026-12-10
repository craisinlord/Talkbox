package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.LeadRequest;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import java.util.Optional;

public interface NpcDirector {
    NpcDirector NONE = new NpcDirector() {};

    default Optional<TbId> walkTo(TbId npc, PlaceRef to, double speed, Then then, boolean wait) {
        return Optional.empty();
    }

    default boolean follow(TbId npc, double distance, double speed, double teleportDistance, int durationTicks) {
        return false;
    }

    default boolean ally(TbId npc, double distance, double speed, double teleportDistance, int durationTicks, boolean crossDimensions) {
        return false;
    }

    default boolean lead(TbId npc, LeadRequest request) {
        return false;
    }

    default boolean stop(TbId npc, Then then) {
        return false;
    }

    default boolean goHome(TbId npc) {
        return false;
    }

    default boolean setHome(TbId npc, PlaceRef to) {
        return false;
    }

    default boolean setIdle(TbId npc, String idle, PlaceRef at, int durationTicks) {
        return false;
    }

    default boolean pilot(TbId npc, PlaceRef to, PilotOrder order, boolean playerShip) {
        return false;
    }
}
