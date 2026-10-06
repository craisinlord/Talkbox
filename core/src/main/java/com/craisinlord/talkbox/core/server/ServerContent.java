package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bootstrap.QuestCategoryLoader;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestLookup;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ServerContent {
    public static final String QUESTS = "quests";
    public static final ServerContent EMPTY = of(ContentSet.EMPTY);

    private final ContentSet content;
    private final QuestLookup quests;
    private final RelationshipCatalog relationships;
    private final Map<TbId, List<QuestDefinition>> byGiver;
    private final Map<TbId, List<QuestDefinition>> byTurnIn;
    private final AutoBinds autoBinds;

    private ServerContent(ContentSet content, boolean questsEnabled) {
        this.content = Objects.requireNonNull(content, "content");
        this.quests = questsEnabled ? QuestCategoryLoader.lookup(content) : QuestLookup.EMPTY;
        this.autoBinds = AutoBinds.of(content.npcs());
        this.relationships = RelationshipCatalog.of(content);
        Map<TbId, List<QuestDefinition>> givers = new HashMap<>();
        Map<TbId, List<QuestDefinition>> turnIns = new HashMap<>();
        for (QuestDefinition quest : quests.quests()) {
            if (quest.giver() != null) {
                givers.computeIfAbsent(quest.giver(), key -> new ArrayList<>()).add(quest);
            }
            if (quest.turnIn() != null) {
                turnIns.computeIfAbsent(quest.turnIn(), key -> new ArrayList<>()).add(quest);
            }
        }
        this.byGiver = Collections.unmodifiableMap(givers);
        this.byTurnIn = Collections.unmodifiableMap(turnIns);
    }

    public static ServerContent of(ContentSet content) {
        return new ServerContent(content, true);
    }

    public static ServerContent of(ContentSet content, PackConfig config) {
        return new ServerContent(content, config.features().isEnabled(QUESTS));
    }

    public AutoBinds autoBinds() {
        return autoBinds;
    }

    public ContentSet content() {
        return content;
    }

    public QuestLookup quests() {
        return quests;
    }

    public RelationshipCatalog relationships() {
        return relationships;
    }

    public List<QuestDefinition> questsGivenBy(TbId npc) {
        return byGiver.getOrDefault(npc, List.of());
    }

    public List<QuestDefinition> questsTurnedInAt(TbId npc) {
        return byTurnIn.getOrDefault(npc, List.of());
    }
}
