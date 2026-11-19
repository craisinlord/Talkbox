package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import java.io.IOException;
import net.minecraft.world.entity.Entity;

public interface NpcModelStore {
    void load(NpcModelDefinition definition) throws IOException;

    boolean liesDown(NpcModelDefinition definition);

    boolean playGesture(Entity disguise, String gesture);

    void stopGesture(Entity disguise);

    void evict(int entityId);

    void unloadAll();
}
