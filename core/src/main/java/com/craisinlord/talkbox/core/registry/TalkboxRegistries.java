package com.craisinlord.talkbox.core.registry;

import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ConditionFactory;

public final class TalkboxRegistries {
    public static final Registry<ConditionFactory> CONDITIONS = new Registry<>("condition");
    public static final Registry<ActionFactory> ACTIONS = new Registry<>("action");

    private TalkboxRegistries() {}

    public static void freezeAll() {
        CONDITIONS.freeze();
        ACTIONS.freeze();
    }
}
