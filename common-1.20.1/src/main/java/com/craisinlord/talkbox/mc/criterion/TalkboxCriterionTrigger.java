package com.craisinlord.talkbox.mc.criterion;

import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.criterion.CriterionFilter;
import com.craisinlord.talkbox.core.criterion.CriterionType;
import com.craisinlord.talkbox.mc.McIds;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.Map;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class TalkboxCriterionTrigger extends SimpleCriterionTrigger<TalkboxCriterionTrigger.Instance> {
    private static final String PLAYER = "player";

    private final CriterionType type;
    private final ResourceLocation id;

    public TalkboxCriterionTrigger(CriterionType type) {
        this.type = type;
        this.id = McIds.toLocation(type.id());
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        JsonObject conditions = json.deepCopy();
        conditions.remove(PLAYER);
        try {
            return new Instance(id, player, CriterionFilter.parse(type, conditions));
        } catch (IllegalArgumentException e) {
            throw new JsonParseException(e.getMessage(), e);
        }
    }

    public void fire(ServerPlayer player, CriterionEvent event) {
        trigger(player, instance -> instance.filter.matches(event));
    }

    public static final class Instance extends AbstractCriterionTriggerInstance {
        private final CriterionFilter filter;

        private Instance(ResourceLocation id, ContextAwarePredicate player, CriterionFilter filter) {
            super(id, player);
            this.filter = filter;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            for (Map.Entry<String, JsonElement> entry : filter.toJson().entrySet()) {
                json.add(entry.getKey(), entry.getValue());
            }
            return json;
        }
    }
}
