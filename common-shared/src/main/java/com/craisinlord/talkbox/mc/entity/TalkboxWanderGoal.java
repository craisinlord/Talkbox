package com.craisinlord.talkbox.mc.entity;

import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

public final class TalkboxWanderGoal extends WaterAvoidingRandomStrollGoal {
    private static final double BASE_SPEED = 1.0;

    private final TalkboxNpcEntity npc;

    public TalkboxWanderGoal(TalkboxNpcEntity npc) {
        super(npc, BASE_SPEED);
        this.npc = npc;
    }

    @Override
    public boolean canUse() {
        return npc.canWander() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return npc.canWander() && super.canContinueToUse();
    }

    @Override
    public void start() {
        mob.getNavigation().moveTo(wantedX, wantedY, wantedZ, npc.wanderSpeed());
    }
}
