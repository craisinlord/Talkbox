package com.craisinlord.talkbox.mc.criterion;

import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.criterion.CriterionFilter;
import com.craisinlord.talkbox.core.criterion.CriterionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public final class TalkboxCriterionTrigger extends SimpleCriterionTrigger<TalkboxCriterionTrigger.Instance> {
    private final Codec<Instance> codec;

    public TalkboxCriterionTrigger(CriterionType type) {
        CriterionFilterCodec filter = new CriterionFilterCodec(type);
        this.codec = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf(CriterionFilterCodec.PLAYER).forGetter(Instance::player),
                filter.forGetter(Instance::filter)).apply(instance, Instance::new));
    }

    @Override
    public Codec<Instance> codec() {
        return codec;
    }

    public void fire(ServerPlayer player, CriterionEvent event) {
        trigger(player, instance -> instance.filter().matches(event));
    }

    public record Instance(Optional<Holder<LootItemCondition>> player, CriterionFilter filter) implements SimpleCriterionTrigger.SimpleInstance {}
}
