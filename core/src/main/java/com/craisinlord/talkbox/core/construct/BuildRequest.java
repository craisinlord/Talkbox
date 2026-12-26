package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.VariableRef;
import java.util.List;
import java.util.Objects;

public record BuildRequest(TbId id, TbId structure, TbId replaces, BuildSite site, TbId village, double speed, boolean effects, boolean entities,
        VariableRef flag, List<BuildStep> steps, BuildCrew crew, List<Resident> residents, boolean ignoreClaims) {
    public static final double DEFAULT_SPEED = 40;
    public static final double MAX_SPEED = 20_000;

    public BuildRequest {
        Objects.requireNonNull(structure, "structure");
        Objects.requireNonNull(site, "site");
        id = id == null ? structure : id;
        steps = steps == null || steps.isEmpty() ? BuildStep.WHOLE : List.copyOf(steps);
        crew = crew == null ? BuildCrew.NONE : crew;
        residents = residents == null ? List.of() : List.copyOf(residents);
        if (!(speed > 0) || speed > MAX_SPEED) {
            throw new IllegalArgumentException("speed must be above 0 and at most " + MAX_SPEED);
        }
    }

    public BuildRequest(TbId id, TbId structure, TbId replaces, BuildSite site, double speed, boolean effects, boolean entities, VariableRef flag) {
        this(id, structure, replaces, site, null, speed, effects, entities, flag, null, null, null, false);
    }

    public BuildRequest at(BuildSite place) {
        return new BuildRequest(id, structure, replaces, place, village, speed, effects, entities, flag, steps, crew, residents, ignoreClaims);
    }

    public BuildRequest anywhere() {
        return new BuildRequest(id, structure, replaces, site, village, speed, effects, entities, flag, steps, crew, residents, true);
    }
}
