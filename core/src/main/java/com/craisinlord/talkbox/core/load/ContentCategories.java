package com.craisinlord.talkbox.core.load;

import java.util.List;
import java.util.Set;

public final class ContentCategories {
    public static final String ROOT = "talkbox";
    public static final String NPC = "npc";
    public static final String DIALOGUE = "dialogue";
    public static final String QUEST = "quest";
    public static final String TRADE = "trade";
    public static final String SEQUENCE = "sequence";
    public static final String TEMPLATE = "template";
    public static final String BARK = "bark";
    public static final String TRIGGER = "trigger";
    public static final String RELATIONSHIP = "relationship";
    public static final String FACTION = "faction";
    public static final String BATTLE = "battle";
    public static final List<String> ALL = List.of(NPC, DIALOGUE, TEMPLATE, QUEST, TRADE, SEQUENCE, BARK, TRIGGER, RELATIONSHIP, FACTION, BATTLE);
    public static final Set<String> BUILT_IN = Set.of(NPC, DIALOGUE, TEMPLATE);

    private ContentCategories() {}
}
