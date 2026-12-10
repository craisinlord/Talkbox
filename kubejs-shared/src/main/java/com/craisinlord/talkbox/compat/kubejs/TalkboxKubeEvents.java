package com.craisinlord.talkbox.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

public final class TalkboxKubeEvents {
    public static final EventGroup GROUP = EventGroup.of("TalkboxEvents");
    public static final EventHandler REGISTER_LOGIC = GROUP.startup("registerLogic", () -> RegisterLogicEvent.class);
    public static final EventHandler CONVERSATION_STARTED = GROUP.server("conversationStarted", () -> TalkboxScriptEvent.class);
    public static final EventHandler NODE_REACHED = GROUP.server("nodeReached", () -> TalkboxScriptEvent.class);
    public static final EventHandler CHOICE_MADE = GROUP.server("choiceMade", () -> TalkboxScriptEvent.class);
    public static final EventHandler CONVERSATION_ENDED = GROUP.server("conversationEnded", () -> TalkboxScriptEvent.class);
    public static final EventHandler QUEST_CHANGED = GROUP.server("questChanged", () -> TalkboxScriptEvent.class);
    public static final EventHandler NPC_ATTACK = GROUP.server("npcAttack", () -> NpcAttackScriptEvent.class);

    private TalkboxKubeEvents() {}
}
