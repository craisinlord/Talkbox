package com.craisinlord.talkbox.core.construct.logic;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;

public final class BuildLogic {
    public static final TbId BUILD = TbId.talkbox("build");
    public static final TbId SUPPLY_BUILD = TbId.talkbox("supply_build");

    private BuildLogic() {}

    public static synchronized void registerAll() {
        if (!TalkboxRegistries.ACTIONS.contains(BUILD)) {
            TalkboxRegistries.ACTIONS.register(BUILD, BuildAction::parse);
            TalkboxRegistries.ACTIONS.register(SUPPLY_BUILD, SupplyBuildAction::parse);
        }
        if (!TalkboxRegistries.CONDITIONS.contains(BUILD)) {
            TalkboxRegistries.CONDITIONS.register(BUILD, BuildCondition::parse);
        }
    }
}
