package com.craisinlord.talkbox.client.entity;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class NpcPlayerModel extends PlayerModel {
    public NpcPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        NpcBodyPoses.apply(this, state);
        if (state instanceof NpcBodyState npc) {
            NpcModelAnimations.apply(npc.animation, this);
        }
    }
}
