package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import dev.latvian.mods.kubejs.event.KubeStartupEvent;

public final class RegisterLogicEvent implements KubeStartupEvent {
    RegisterLogicEvent() {}

    public boolean condition(String id, ScriptLogic.ScriptCondition predicate) {
        TbId parsed = parse(id, "condition");
        if (parsed == null || predicate == null) {
            return false;
        }
        try {
            TalkboxRegistries.CONDITIONS.register(parsed, ScriptLogic.conditionFactory(parsed, predicate));
            return true;
        } catch (IllegalStateException e) {
            Talkbox.LOGGER.warn("KubeJS could not register Talkbox condition {}: {}", parsed, e.getMessage());
            return false;
        }
    }

    public boolean action(String id, ScriptLogic.ScriptAction callback) {
        TbId parsed = parse(id, "action");
        if (parsed == null || callback == null) {
            return false;
        }
        try {
            TalkboxRegistries.ACTIONS.register(parsed, ScriptLogic.actionFactory(parsed, callback));
            return true;
        } catch (IllegalStateException e) {
            Talkbox.LOGGER.warn("KubeJS could not register Talkbox action {}: {}", parsed, e.getMessage());
            return false;
        }
    }

    public boolean isFrozen() {
        return TalkboxBootstrap.isFrozen();
    }

    private static TbId parse(String id, String what) {
        if (id == null || id.indexOf(':') <= 0) {
            Talkbox.LOGGER.warn("KubeJS Talkbox {} id '{}' must look like <namespace>:<id>", what, id);
            return null;
        }
        TbId parsed = TbId.tryParse(id.trim(), TbId.DEFAULT_NAMESPACE);
        if (parsed == null) {
            Talkbox.LOGGER.warn("KubeJS Talkbox {} id '{}' is not a valid id", what, id);
        }
        return parsed;
    }
}
