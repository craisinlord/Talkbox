package com.craisinlord.talkbox.compat.kubejs;

import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingsEvent;

public final class TalkboxKubePlugin extends KubeJSPlugin {
    @Override
    public void registerEvents() {
        TalkboxKubeEvents.GROUP.register();
    }

    @Override
    public void registerBindings(BindingsEvent event) {
        if (event.getType().isServer()) {
            event.add("Talkbox", TalkboxScriptApi.INSTANCE);
        }
    }
}
