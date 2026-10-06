package com.craisinlord.talkbox.core.bootstrap;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestLookup;
import com.craisinlord.talkbox.core.quest.def.QuestParser;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import com.craisinlord.talkbox.core.quest.def.TimeLimit;
import com.craisinlord.talkbox.core.quest.def.WaypointSpec;
import com.google.gson.JsonObject;

public final class QuestCategoryLoader implements CategoryLoader<QuestDefinition> {
    public static final QuestCategoryLoader INSTANCE = new QuestCategoryLoader();

    private QuestCategoryLoader() {}

    public static QuestLookup lookup(ContentSet content) {
        return QuestLookup.of(content.all(INSTANCE).values());
    }

    @Override
    public String category() {
        return ContentCategories.QUEST;
    }

    @Override
    public Class<QuestDefinition> type() {
        return QuestDefinition.class;
    }

    @Override
    public QuestDefinition parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A quest needs a file id");
        }
        return QuestParser.parse(id, json, ctx);
    }

    @Override
    public void validate(QuestDefinition quest, ContentSet content, ParseContext ctx) {
        if (quest.giver() != null && content.npc(quest.giver()).isEmpty()) {
            ctx.at("giver").warn("Unknown giver NPC '" + quest.giver() + "'");
        }
        if (quest.turnIn() != null && !quest.turnIn().equals(quest.giver()) && content.npc(quest.turnIn()).isEmpty()) {
            ctx.at("turn_in").warn("Unknown turn-in NPC '" + quest.turnIn() + "'");
        }
        if (!quest.abandonable() && !quest.onAbandon().isEmpty()) {
            ctx.at("on_abandon").warn("\"on_abandon\" never runs because \"abandonable\" is false");
        }
        for (int i = 0; i < quest.stages().size(); i++) {
            QuestStage stage = quest.stages().get(i);
            ParseContext stageCtx = ctx.at("stages").at(i);
            TimeLimit limit = stage.timeLimit();
            if (limit != null && quest.timeLimit() != null && limit.clock() == quest.timeLimit().clock()
                    && limit.amount() >= quest.timeLimit().amount()) {
                stageCtx.at("time_limit").warn("This stage's time limit is not shorter than the quest's, so it never fires first");
            }
            for (int j = 0; j < stage.objectives().size(); j++) {
                ObjectiveDefinition objective = stage.objectives().get(j);
                WaypointSpec waypoint = objective.waypoint();
                if (waypoint != null && waypoint.npc() != null && content.npc(waypoint.npc()).isEmpty()) {
                    stageCtx.at("objectives").at(j).at("waypoint").warn("Unknown waypoint NPC '" + waypoint.npc() + "'");
                }
            }
        }
        for (TbId required : quest.requires()) {
            if (required.equals(quest.id())) {
                ctx.at("requires").error("A quest cannot require itself");
            } else if (!content.contains(ContentCategories.QUEST, required)) {
                ctx.at("requires").warn("Unknown required quest '" + required + "'");
            }
        }
    }
}
