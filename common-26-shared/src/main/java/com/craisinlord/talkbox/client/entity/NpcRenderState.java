package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;

public final class NpcRenderState extends EntityRenderState {
    public final NpcBodyState body = new NpcBodyState();
    public boolean slimSkin;
    public EntityRenderState disguise;
    public Entity disguised;
    public float disguiseScale = 1f;
    public NpcModelDefinition model;
    public Object modelState;
    public float modelShadow;
    public FormattedCharSequence labelName;
    public FormattedCharSequence labelTitle;
    public MarkerKind marker = MarkerKind.NONE;
    public float labelHeight;
    public float markerBob;
    public boolean labelsInRange;
}
