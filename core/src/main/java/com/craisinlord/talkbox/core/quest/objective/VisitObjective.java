package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;

public record VisitObjective(TbId dimension, Area area, TbId structure, TbId biome) implements ObjectiveLogic {
    public record Area(double x, double y, double z, double radius) {
        public Area {
            if (radius <= 0) {
                throw new IllegalArgumentException("radius must be > 0");
            }
        }

        public boolean contains(QuestEvent.Move move) {
            return move.distanceSquared(x, y, z) <= radius * radius;
        }
    }

    public VisitObjective {
        if (dimension == null && area == null && structure == null && biome == null) {
            throw new IllegalArgumentException("visit needs a dimension, position, structure or biome");
        }
    }

    public static VisitObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        TbId dimension = JsonFields.optId(json, "dimension", QuestObjectives.MINECRAFT, ctx);
        TbId structure = JsonFields.optId(json, "structure", QuestObjectives.MINECRAFT, ctx);
        TbId biome = JsonFields.optId(json, "biome", QuestObjectives.MINECRAFT, ctx);
        Area area = null;
        JsonObject position = JsonFields.optObject(json, "position", ctx);
        if (position != null) {
            ParseContext at = ctx.at("position");
            double radius = JsonFields.optDouble(position, "radius", 8, at);
            if (radius <= 0) {
                throw at.at("radius").fail("Radius must be greater than 0");
            }
            area = new Area(
                    JsonFields.requireDouble(position, "x", at),
                    JsonFields.requireDouble(position, "y", at),
                    JsonFields.requireDouble(position, "z", at),
                    radius);
        }
        if (dimension == null && area == null && structure == null && biome == null) {
            throw ctx.fail("visit needs \"position\", \"structure\", \"biome\" or \"dimension\"");
        }
        return new VisitObjective(dimension, area, structure, biome);
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.Move move) {
            return matches(move) ? required : progress;
        }
        if (event instanceof QuestEvent.Poll && area == null && structure == null && matchesWorld(ctx)) {
            return required;
        }
        return progress;
    }

    @Override
    public String describe() {
        if (structure != null) {
            return "visit structure " + structure;
        }
        if (biome != null) {
            return "visit biome " + biome;
        }
        return area != null ? "visit " + area : "visit dimension " + dimension;
    }

    private boolean matches(QuestEvent.Move move) {
        return (dimension == null || dimension.equals(move.dimension()))
                && (area == null || area.contains(move))
                && (structure == null || move.structures().contains(structure))
                && (biome == null || biome.equals(move.biome()));
    }

    private boolean matchesWorld(EvalContext ctx) {
        return (dimension == null || dimension.equals(ctx.world().dimension()))
                && (biome == null || biome.equals(ctx.world().biome()));
    }
}
