package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.gesture.GesturePose;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

public final class NpcBodyState extends AvatarRenderState {
    public final GesturePose gesture = new GesturePose();
    public boolean hasGesture;
    public boolean riding;
    public NpcModelAnimations.Pose animation;
    public NpcPose npcPose = NpcPose.STAND;
    public Identifier skinTexture = NpcSkinCache.defaultSkin(false).texture();
}
