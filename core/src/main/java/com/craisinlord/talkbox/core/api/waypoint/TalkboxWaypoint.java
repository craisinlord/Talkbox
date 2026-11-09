package com.craisinlord.talkbox.core.api.waypoint;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;

public interface TalkboxWaypoint {
    TbId id();

    Optional<String> objective();

    String label();

    Optional<TbId> dimension();

    double x();

    double y();

    double z();

    boolean followsNpc();

    default boolean isQuest() {
        return objective().isPresent();
    }
}
