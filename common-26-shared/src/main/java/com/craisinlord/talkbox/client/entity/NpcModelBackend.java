package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;

public interface NpcModelBackend extends NpcModelStore {
    Object extract(TalkboxNpcEntity npc, NpcModelDefinition definition, ModelPlayback.Frame frame, int light, float partialTick);

    void submit(Object state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera);
}
