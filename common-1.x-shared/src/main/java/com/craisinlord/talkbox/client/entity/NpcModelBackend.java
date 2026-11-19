package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

public interface NpcModelBackend extends NpcModelStore {
    void render(TalkboxNpcEntity npc, NpcModelDefinition definition, ModelPlayback.Frame frame, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light);
}
