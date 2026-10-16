package com.craisinlord.talkbox.client.entity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public final class NpcArmorModel extends HumanoidModel<AvatarRenderState> {
    public NpcArmorModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        NpcBodyPoses.apply(this, state);
    }
}
