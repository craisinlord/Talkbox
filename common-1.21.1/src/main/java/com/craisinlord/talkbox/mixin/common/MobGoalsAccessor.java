package com.craisinlord.talkbox.mixin.common;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface MobGoalsAccessor {
    @Accessor("goalSelector")
    GoalSelector talkbox$goalSelector();

    @Accessor("targetSelector")
    GoalSelector talkbox$targetSelector();
}
