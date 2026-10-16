package com.craisinlord.talkbox.client.entity;

import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

final class DisguiseSwing {
    private DisguiseSwing() {}

    static void apply(EntityRenderState state, float progress) {
        if (state instanceof ArmedEntityRenderState armed) {
            armed.attackArm = armed.mainArm;
            armed.attackTime = progress;
        }
    }
}
